"""Actions that run on every device in a device group."""
from __future__ import annotations

from django.core.exceptions import ValidationError
from django.db.models import Q

from apps.devices.models import AgentRelease, Device, DeviceGroup
from apps.devices.services.commands import CommandService
from apps.devices.services.ota import enqueue_ota, latest_release
from apps.messaging.services.messages import MessageService
from apps.routing.exceptions import RateLimitExceeded, RoutingError

GROUP_CONTROL_ACTIONS = {
    "sync",
    "restart_agent",
    "clear_queue",
    "refresh_sim",
    "enable_logs",
    "hide_launcher",
    "show_launcher",
    "lock_ui",
    "unlock_ui",
    "set_passcode",
    "clear_passcode",
    "set_dialer_code",
}


class GroupActionError(Exception):
    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code
        self.message = message


def _active_devices(group: DeviceGroup) -> list[Device]:
    return list(group.devices.exclude(status=Device.Status.DISABLED))


def _send_sms(group: DeviceGroup, params: dict) -> dict:
    to = (params.get("to") or "").strip()
    text = params.get("text") or ""
    if not to or not text.strip():
        raise GroupActionError("BAD_REQUEST", "to and text are required")
    devices = [d for d in _active_devices(group) if d.is_paired]
    if not devices:
        raise GroupActionError("NO_DEVICE_IN_GROUP", "No paired device in this group")
    devices.sort(
        key=lambda d: (
            0 if d.status == Device.Status.ONLINE else 1,
            -int(d.health_score or 0),
            d.name,
        )
    )
    device = devices[0]
    try:
        message = MessageService.enqueue(
            tenant=group.tenant,
            to_number=to,
            body=text,
            device=device,
        )
    except (ValueError, RoutingError, RateLimitExceeded) as exc:
        raise GroupActionError("SEND_FAILED", str(exc)) from exc
    return {
        "action": "send_sms",
        "message_id": str(message.id),
        "device_id": str(device.id),
        "count": 1,
    }


def _install_update(group: DeviceGroup, params: dict, *, user=None, request=None) -> dict:
    release_id = params.get("release_id") or None
    release = None
    if release_id:
        try:
            release = AgentRelease.objects.filter(
                Q(tenant=group.tenant) | Q(tenant__isnull=True), id=release_id
            ).first()
        except (ValidationError, ValueError):
            release = None
    else:
        release = latest_release(tenant=group.tenant)
    if release is None:
        raise GroupActionError("NO_RELEASE", "No active agent release")
    command_ids = []
    for device in _active_devices(group):
        command = enqueue_ota(
            device=device,
            release=release,
            user=user,
            request=request,
        )
        command_ids.append(str(command.id))
    return {
        "action": "install_update",
        "release_id": str(release.id),
        "version": release.version,
        "count": len(command_ids),
        "command_ids": command_ids,
    }


def run_group_action(
    *,
    group: DeviceGroup,
    action: str,
    params: dict,
    user=None,
    request=None,
) -> dict:
    params = params or {}
    if action == "send_sms":
        return _send_sms(group, params)
    if action == "install_update":
        return _install_update(group, params, user=user, request=request)
    if action in GROUP_CONTROL_ACTIONS:
        command_ids = []
        for device in _active_devices(group):
            command = CommandService.enqueue(
                device=device,
                action=action,
                params=params,
                user=user,
            )
            command_ids.append(str(command.id))
        return {
            "action": action,
            "count": len(command_ids),
            "command_ids": command_ids,
        }
    raise GroupActionError("BAD_REQUEST", f"Unsupported group action: {action}")
