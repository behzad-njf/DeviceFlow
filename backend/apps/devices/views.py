from rest_framework import status
from rest_framework.permissions import AllowAny
from rest_framework.response import Response
from rest_framework.views import APIView

from apps.common.permissions import RequirePermission
from apps.devices.authentication import DeviceTokenAuthentication
from apps.devices.models import AgentRelease, Device, DeviceCommand, DeviceEvent, DeviceGroup
from apps.devices.services.commands import CommandService
from apps.devices.services.groups import GroupActionError, run_group_action
from apps.devices.services.ota import (
    enqueue_ota,
    latest_release,
    serialize_release,
    sha256_file,
)
from apps.devices.services.pairing import DeviceService
from apps.messaging.services.messages import MessageService
from apps.realtime.events import queue_summary_for_device

from .serializers import (
    AgentPairSerializer,
    DeviceActionSerializer,
    DeviceCommandCreateSerializer,
    DeviceCommandSerializer,
    DeviceEventSerializer,
    DeviceSerializer,
    DeviceUpdateSerializer,
    HeartbeatSerializer,
    PairingCodeCreateSerializer,
)


class DeviceListView(APIView):
    permission_classes = [RequirePermission]
    required_permission = "devices.read"

    def get(self, request):
        qs = Device.objects.filter(tenant=request.tenant).prefetch_related("sims")
        status_filter = request.query_params.get("status")
        q = request.query_params.get("q")
        if status_filter:
            qs = qs.filter(status=status_filter)
        if q:
            qs = qs.filter(name__icontains=q)
        return Response({"results": DeviceSerializer(qs, many=True).data})


class DeviceDetailView(APIView):
    permission_classes = [RequirePermission]

    def get_permissions(self):
        self.required_permission = (
            "devices.write"
            if self.request.method in {"PATCH", "DELETE"}
            else "devices.read"
        )
        return super().get_permissions()

    def _get(self, request, device_id):
        return (
            Device.objects.filter(tenant=request.tenant, id=device_id)
            .prefetch_related("sims")
            .first()
        )

    def get(self, request, device_id):
        device = self._get(request, device_id)
        if not device:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Device not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        return Response(DeviceSerializer(device).data)

    def patch(self, request, device_id):
        device = self._get(request, device_id)
        if not device:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Device not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        serializer = DeviceUpdateSerializer(device, data=request.data, partial=True)
        serializer.is_valid(raise_exception=True)
        serializer.save()
        return Response(DeviceSerializer(device).data)

    def delete(self, request, device_id):
        device = self._get(request, device_id)
        if not device:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Device not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        device.status = Device.Status.DISABLED
        device.device_token_hash = ""
        device.save(update_fields=["status", "device_token_hash", "updated_at"])
        return Response(status=status.HTTP_204_NO_CONTENT)


class PairingCodeCreateView(APIView):
    permission_classes = [RequirePermission]
    required_permission = "devices.write"

    def post(self, request):
        serializer = PairingCodeCreateSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        device, code = DeviceService.create_pairing(
            tenant=request.tenant,
            name=serializer.validated_data.get("name") or "",
        )
        return Response(
            {
                "device_id": str(device.id),
                "name": device.name,
                "code": code,
                "expires_at": device.pairing_code_expires_at,
            },
            status=status.HTTP_201_CREATED,
        )


class DeviceEventsView(APIView):
    permission_classes = [RequirePermission]
    required_permission = "devices.read"

    def get(self, request, device_id):
        device = Device.objects.filter(tenant=request.tenant, id=device_id).first()
        if not device:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Device not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        try:
            page = max(1, int(request.query_params.get("page", 1)))
        except (TypeError, ValueError):
            page = 1
        try:
            page_size = int(request.query_params.get("page_size", 20))
        except (TypeError, ValueError):
            page_size = 20
        page_size = max(1, min(page_size, 100))

        qs = DeviceEvent.objects.filter(device=device)
        total = qs.count()
        start = (page - 1) * page_size
        events = qs[start : start + page_size]
        total_pages = max(1, (total + page_size - 1) // page_size)
        return Response(
            {
                "results": DeviceEventSerializer(events, many=True).data,
                "pagination": {
                    "page": page,
                    "page_size": page_size,
                    "total": total,
                    "total_pages": total_pages,
                    "has_next": page < total_pages,
                    "has_prev": page > 1,
                },
            }
        )


class DeviceCommandDetailView(APIView):
    permission_classes = [RequirePermission]
    required_permission = "devices.read"

    def get(self, request, device_id, command_id):
        device = Device.objects.filter(tenant=request.tenant, id=device_id).first()
        if not device:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Device not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        command = DeviceCommand.objects.filter(device=device, id=command_id).first()
        if not command:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Command not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        return Response(DeviceCommandSerializer(command).data)


class DeviceQueueView(APIView):
    permission_classes = [RequirePermission]
    required_permission = "queues.read"

    def get(self, request, device_id):
        device = Device.objects.filter(tenant=request.tenant, id=device_id).first()
        if not device:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Device not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        summary = queue_summary_for_device(device)
        summary["name"] = device.name
        summary["status"] = device.status
        return Response(summary)


class DeviceCommandCreateView(APIView):
    permission_classes = [RequirePermission]
    required_permission = "devices.command"

    def post(self, request, device_id):
        device = Device.objects.filter(tenant=request.tenant, id=device_id).first()
        if not device:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Device not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        serializer = DeviceCommandCreateSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        try:
            command = CommandService.enqueue(
                device=device,
                action=serializer.validated_data["command"],
                params=serializer.validated_data.get("params") or {},
                user=request.user,
            )
        except ValueError as exc:
            return Response(
                {"error": {"code": "BAD_REQUEST", "message": str(exc), "details": None}},
                status=status.HTTP_400_BAD_REQUEST,
            )
        return Response(DeviceCommandSerializer(command).data, status=status.HTTP_201_CREATED)


class DeviceActionView(APIView):
    """Generic capability-based actions (Platform API)."""

    permission_classes = [RequirePermission]
    required_permission = "devices.command"

    def post(self, request, device_id):
        from apps.devices.services.actions import ActionError, enqueue_action

        device = Device.objects.filter(tenant=request.tenant, id=device_id).first()
        if not device:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Device not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        serializer = DeviceActionSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        try:
            command = enqueue_action(
                device=device,
                capability=serializer.validated_data["capability"],
                params=serializer.validated_data.get("params") or {},
                user=request.user,
            )
        except ActionError as exc:
            return Response(
                {"error": {"code": exc.code, "message": exc.message, "details": None}},
                status=status.HTTP_400_BAD_REQUEST,
            )
        return Response(DeviceCommandSerializer(command).data, status=status.HTTP_201_CREATED)


class AgentPairView(APIView):
    permission_classes = [AllowAny]
    authentication_classes = []

    def post(self, request):
        serializer = AgentPairSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        try:
            device, token = DeviceService.pair_device(
                code=serializer.validated_data["pairing_code"],
                device_info=serializer.validated_data.get("device_info") or {},
            )
        except ValueError as exc:
            return Response(
                {
                    "error": {
                        "code": "BAD_REQUEST",
                        "message": str(exc),
                        "details": None,
                    }
                },
                status=status.HTTP_400_BAD_REQUEST,
            )
        return Response(
            {
                "device_id": str(device.id),
                "device_token": token,
                "name": device.name,
                "config": {
                    "heartbeat_interval_sec": 15,
                    "poll_interval_sec": 3,
                },
            },
            status=status.HTTP_201_CREATED,
        )


class AgentHeartbeatView(APIView):
    authentication_classes = [DeviceTokenAuthentication]
    permission_classes = [AllowAny]

    def post(self, request):
        if not getattr(request, "device", None):
            return Response(
                {"error": {"code": "UNAUTHORIZED", "message": "Device auth required", "details": None}},
                status=status.HTTP_401_UNAUTHORIZED,
            )
        serializer = HeartbeatSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        DeviceService.ingest_heartbeat(device=request.device, payload=serializer.validated_data)
        MessageService.promote_retries()
        return Response({"status": "ok", "device_status": request.device.status})


class AgentPendingCommandsView(APIView):
    authentication_classes = [DeviceTokenAuthentication]
    permission_classes = [AllowAny]

    def get(self, request):
        if not getattr(request, "device", None):
            return Response(
                {"error": {"code": "UNAUTHORIZED", "message": "Device auth required", "details": None}},
                status=status.HTTP_401_UNAUTHORIZED,
            )
        MessageService.promote_retries()
        messages = MessageService.pending_for_device(request.device)
        commands = []
        for message in messages:
            commands.append(
                {
                    "type": "command.send_sms",
                    "command_id": str(message.id),
                    "payload": {
                        "message_id": str(message.id),
                        "to": message.to_number,
                        "text": message.body,
                        "sim_slot": message.sim_slot.slot_index if message.sim_slot else None,
                        "timeout_sec": 60,
                    },
                }
            )
        for command in CommandService.pending_for_device(request.device):
            command.status = DeviceCommand.Status.SENT
            command.save(update_fields=["status", "updated_at"])
            commands.append(
                {
                    "type": "command.control",
                    "command_id": str(command.id),
                    "payload": {
                        "action": command.action,
                        "params": command.params,
                    },
                }
            )
        return Response({"results": commands})


class AgentCommandAckView(APIView):
    authentication_classes = [DeviceTokenAuthentication]
    permission_classes = [AllowAny]

    def post(self, request, command_id):
        if not getattr(request, "device", None):
            return Response(
                {"error": {"code": "UNAUTHORIZED", "message": "Device auth required", "details": None}},
                status=status.HTTP_401_UNAUTHORIZED,
            )
        command = DeviceCommand.objects.filter(
            id=command_id, device=request.device
        ).first()
        if not command:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Command not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        status_value = request.data.get("status") or "acked"
        try:
            command = CommandService.ack(
                command=command,
                status=status_value,
                result=request.data.get("result") or {},
            )
        except ValueError as exc:
            return Response(
                {"error": {"code": "BAD_REQUEST", "message": str(exc), "details": None}},
                status=status.HTTP_400_BAD_REQUEST,
            )
        # OTA success: bump reported agent version from command params / result
        if (
            command.action == DeviceCommand.Action.INSTALL_UPDATE
            and command.status == DeviceCommand.Status.ACKED
        ):
            new_version = (
                (command.result or {}).get("version")
                or (command.params or {}).get("version")
            )
            if new_version:
                request.device.agent_version = str(new_version)
                request.device.save(update_fields=["agent_version", "updated_at"])
        return Response(DeviceCommandSerializer(command).data)


class AgentReleaseListCreateView(APIView):
    permission_classes = [RequirePermission]

    def get_permissions(self):
        self.required_permission = (
            "devices.write" if self.request.method == "POST" else "devices.read"
        )
        return super().get_permissions()

    def get(self, request):
        from django.db.models import Q

        qs = (
            AgentRelease.objects.filter(
                Q(tenant=request.tenant) | Q(tenant__isnull=True)
            )
            .prefetch_related("target_devices")
            .order_by("-created_at")[:50]
        )
        return Response(
            {"results": [serialize_release(release, request) for release in qs]}
        )

    def post(self, request):
        version = (request.data.get("version") or "").strip()
        if not version:
            return Response(
                {"error": {"code": "BAD_REQUEST", "message": "version required", "details": None}},
                status=status.HTTP_400_BAD_REQUEST,
            )
        rollout_percent = _parse_rollout_percent(request.data.get("rollout_percent", 100))
        if rollout_percent is None:
            return Response(
                {
                    "error": {
                        "code": "BAD_REQUEST",
                        "message": "rollout_percent must be 0-100",
                        "details": None,
                    }
                },
                status=status.HTTP_400_BAD_REQUEST,
            )
        release = AgentRelease(
            tenant=request.tenant,
            version=version,
            changelog=request.data.get("changelog") or "",
            download_url=request.data.get("download_url") or "",
            is_active=bool(request.data.get("is_active", True)),
            rollout_percent=rollout_percent,
        )
        apk = request.FILES.get("apk")
        if apk:
            release.apk = apk
        release.save()
        if release.apk and not release.checksum_sha256:
            try:
                release.checksum_sha256 = sha256_file(release.apk.path)
                release.save(update_fields=["checksum_sha256"])
            except Exception:
                pass
        if request.data.get("checksum_sha256"):
            release.checksum_sha256 = request.data["checksum_sha256"]
            release.save(update_fields=["checksum_sha256"])
        if "target_device_ids" in request.data:
            _set_target_devices(release, request.tenant, request.data.get("target_device_ids"))
        release.refresh_from_db()
        return Response(
            serialize_release(release, request),
            status=status.HTTP_201_CREATED,
        )


class AgentReleaseDetailView(APIView):
    permission_classes = [RequirePermission]

    def get_permissions(self):
        self.required_permission = (
            "devices.write" if self.request.method == "PATCH" else "devices.read"
        )
        return super().get_permissions()

    def _get(self, request, release_id):
        from django.db.models import Q

        return (
            AgentRelease.objects.filter(
                Q(tenant=request.tenant) | Q(tenant__isnull=True), id=release_id
            )
            .prefetch_related("target_devices")
            .first()
        )

    def get(self, request, release_id):
        release = self._get(request, release_id)
        if not release:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Release not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        return Response(serialize_release(release, request))

    def patch(self, request, release_id):
        release = self._get(request, release_id)
        if not release:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Release not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        if "is_active" in request.data:
            release.is_active = bool(request.data.get("is_active"))
        if "rollout_percent" in request.data:
            rollout_percent = _parse_rollout_percent(request.data.get("rollout_percent"))
            if rollout_percent is None:
                return Response(
                    {
                        "error": {
                            "code": "BAD_REQUEST",
                            "message": "rollout_percent must be 0-100",
                            "details": None,
                        }
                    },
                    status=status.HTTP_400_BAD_REQUEST,
                )
            release.rollout_percent = rollout_percent
        if "changelog" in request.data:
            release.changelog = request.data.get("changelog") or ""
        release.save()
        if "target_device_ids" in request.data:
            _set_target_devices(release, request.tenant, request.data.get("target_device_ids"))
        release.refresh_from_db()
        return Response(serialize_release(release, request))


class DeviceOtaPushView(APIView):
    permission_classes = [RequirePermission]
    required_permission = "devices.command"

    def post(self, request, device_id):
        device = Device.objects.filter(tenant=request.tenant, id=device_id).first()
        if not device:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Device not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        release_id = request.data.get("release_id")
        if release_id:
            from django.db.models import Q

            release = AgentRelease.objects.filter(
                Q(tenant=request.tenant) | Q(tenant__isnull=True), id=release_id
            ).first()
        else:
            release = latest_release(tenant=request.tenant)
        if release is None:
            return Response(
                {"error": {"code": "NO_RELEASE", "message": "No active agent release", "details": None}},
                status=status.HTTP_400_BAD_REQUEST,
            )
        command = enqueue_ota(
            device=device, release=release, user=request.user, request=request
        )
        return Response(DeviceCommandSerializer(command).data, status=status.HTTP_201_CREATED)


class AgentOtaCheckView(APIView):
    authentication_classes = [DeviceTokenAuthentication]
    permission_classes = [AllowAny]

    def get(self, request):
        if not getattr(request, "device", None):
            return Response(
                {"error": {"code": "UNAUTHORIZED", "message": "Device auth required", "details": None}},
                status=status.HTTP_401_UNAUTHORIZED,
            )
        release = latest_release(tenant=request.device.tenant, device=request.device)
        if release is None:
            return Response({"update_available": False})
        current = request.device.agent_version or ""
        available = release.version != current
        return Response(
            {
                "update_available": available,
                "current_version": current,
                "latest_version": release.version,
                "download_url": release.resolved_download_url(request),
                "checksum_sha256": release.checksum_sha256,
                "changelog": release.changelog,
            }
        )


def _serialize_group(group: DeviceGroup) -> dict:
    devices = list(group.devices.all())
    return {
        "id": str(group.id),
        "name": group.name,
        "device_ids": [str(d.id) for d in devices],
        "device_count": len(devices),
        "created_at": group.created_at,
    }


def _set_group_devices(group: DeviceGroup, ids) -> None:
    from django.core.exceptions import ValidationError

    if not isinstance(ids, (list, tuple)):
        ids = []
    try:
        devices = list(Device.objects.filter(tenant=group.tenant, id__in=ids))
    except (ValidationError, ValueError, TypeError):
        devices = []
    group.devices.set(devices)


class DeviceGroupListView(APIView):
    permission_classes = [RequirePermission]

    def get_permissions(self):
        self.required_permission = (
            "devices.write" if self.request.method == "POST" else "devices.read"
        )
        return super().get_permissions()

    def get(self, request):
        qs = DeviceGroup.objects.filter(tenant=request.tenant).prefetch_related("devices")
        return Response({"results": [_serialize_group(g) for g in qs]})

    def post(self, request):
        name = (request.data.get("name") or "").strip()
        if not name:
            return Response(
                {"error": {"code": "BAD_REQUEST", "message": "name required", "details": None}},
                status=status.HTTP_400_BAD_REQUEST,
            )
        if DeviceGroup.objects.filter(tenant=request.tenant, name=name).exists():
            return Response(
                {
                    "error": {
                        "code": "GROUP_EXISTS",
                        "message": "A group with this name already exists",
                        "details": None,
                    }
                },
                status=status.HTTP_400_BAD_REQUEST,
            )
        group = DeviceGroup.objects.create(tenant=request.tenant, name=name)
        _set_group_devices(group, request.data.get("device_ids"))
        return Response(_serialize_group(group), status=status.HTTP_201_CREATED)


class DeviceGroupDetailView(APIView):
    permission_classes = [RequirePermission]

    def get_permissions(self):
        self.required_permission = (
            "devices.write"
            if self.request.method in {"PATCH", "DELETE"}
            else "devices.read"
        )
        return super().get_permissions()

    def _get(self, request, group_id):
        return (
            DeviceGroup.objects.filter(tenant=request.tenant, id=group_id)
            .prefetch_related("devices")
            .first()
        )

    def get(self, request, group_id):
        group = self._get(request, group_id)
        if not group:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Group not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        return Response(_serialize_group(group))

    def patch(self, request, group_id):
        group = self._get(request, group_id)
        if not group:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Group not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        if "name" in request.data:
            name = (request.data.get("name") or "").strip()
            if not name:
                return Response(
                    {
                        "error": {
                            "code": "BAD_REQUEST",
                            "message": "name required",
                            "details": None,
                        }
                    },
                    status=status.HTTP_400_BAD_REQUEST,
                )
            duplicate = (
                DeviceGroup.objects.filter(tenant=request.tenant, name=name)
                .exclude(id=group.id)
                .exists()
            )
            if duplicate:
                return Response(
                    {
                        "error": {
                            "code": "GROUP_EXISTS",
                            "message": "A group with this name already exists",
                            "details": None,
                        }
                    },
                    status=status.HTTP_400_BAD_REQUEST,
                )
            group.name = name
            group.save(update_fields=["name", "updated_at"])
        if "device_ids" in request.data:
            _set_group_devices(group, request.data.get("device_ids"))
        return Response(_serialize_group(group))

    def delete(self, request, group_id):
        group = self._get(request, group_id)
        if not group:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Group not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        group.delete()
        return Response(status=status.HTTP_204_NO_CONTENT)


class DeviceGroupActionView(APIView):
    permission_classes = [RequirePermission]
    required_permission = "devices.command"

    def post(self, request, group_id):
        group = DeviceGroup.objects.filter(tenant=request.tenant, id=group_id).first()
        if not group:
            return Response(
                {"error": {"code": "NOT_FOUND", "message": "Group not found", "details": None}},
                status=status.HTTP_404_NOT_FOUND,
            )
        action = (request.data.get("action") or "").strip()
        params = request.data.get("params") or {}
        user = request.user if getattr(request.user, "is_authenticated", False) else None
        try:
            result = run_group_action(
                group=group,
                action=action,
                params=params,
                user=user,
                request=request,
            )
        except GroupActionError as exc:
            return Response(
                {"error": {"code": exc.code, "message": exc.message, "details": None}},
                status=status.HTTP_400_BAD_REQUEST,
            )
        return Response(result)


def _parse_rollout_percent(raw) -> int | None:
    try:
        value = int(raw)
    except (TypeError, ValueError):
        return None
    if value < 0 or value > 100:
        return None
    return value


def _set_target_devices(release, tenant, ids) -> None:
    from django.core.exceptions import ValidationError

    if not isinstance(ids, (list, tuple)):
        ids = []
    try:
        devices = list(Device.objects.filter(tenant=tenant, id__in=ids))
    except (ValidationError, ValueError, TypeError):
        devices = []
    release.target_devices.set(devices)

