from django.db import transaction

from apps.devices.models import Device, DeviceEvent
from apps.messaging.models import Message, MessageAttempt
from apps.projects.models import ProjectDevice
from apps.routing.models import TenantRoutingConfig
from apps.routing.services.engine import get_or_create_config, route_message


@transaction.atomic
def failover_device_messages(device: Device) -> int:
    """Re-route assigned/retrying messages away from an offline/unhealthy device."""
    config = get_or_create_config(device.tenant)
    if not config.ha_enabled:
        return 0

    qs = (
        Message.objects.select_for_update()
        .filter(
            device=device,
            status__in=[
                Message.Status.ASSIGNED,
                Message.Status.RETRYING,
                Message.Status.QUEUED,
            ],
        )
        .select_related("project")
    )
    moved = 0
    for message in qs:
        result = route_message(
            tenant=message.tenant,
            to_number=message.to_number,
            mode=message.mode,
            project=message.project,
            exclude_device_ids={device.id},
        )
        if result.device is None or result.device.id == device.id:
            continue
        message.device = result.device
        message.sim_slot = result.sim_slot
        message.status = Message.Status.ASSIGNED
        message.next_retry_at = None
        message.error_code = ""
        message.error_message = ""
        message.save()
        MessageAttempt.objects.create(
            message=message,
            device=result.device,
            result="failover",
            detail=f"HA moved from {device.name}",
        )
        DeviceEvent.objects.create(
            device=result.device,
            type="sms.failover",
            payload={"message_id": str(message.id), "from_device": str(device.id)},
        )
        from apps.realtime.events import publish_message_updated

        publish_message_updated(message)
        moved += 1
    return moved


def maybe_sim_failover_on_failure(message: Message) -> Message | None:
    """On send failure, move the message to another active SIM on the same device."""
    if message.device is None or message.sim_slot_id is None:
        return None
    if message.retry_count >= message.max_retries:
        return None
    device = message.device
    if message.project_id:
        link = ProjectDevice.objects.filter(
            project_id=message.project_id, device=device
        ).first()
        if link is not None and not link.sim_fallback_enabled:
            return None
    config = get_or_create_config(message.tenant)
    quota = int(config.sim_daily_quota_default or 0)
    current = message.sim_slot
    sims = [
        sim
        for sim in device.sims.filter(is_active=True).exclude(id=current.id)
        if not sim.is_quota_exhausted(quota)
    ]
    if not sims:
        return None
    current_operator = (current.operator or "").strip().lower()
    sims.sort(
        key=lambda sim: (
            0
            if current_operator
            and (sim.operator or "").strip().lower() == current_operator
            else 1,
            sim.daily_sent,
            sim.slot_index,
        )
    )
    alt = sims[0]
    message.sim_slot = alt
    message.status = Message.Status.ASSIGNED
    message.retry_count += 1
    message.next_retry_at = None
    message.error_code = ""
    message.error_message = ""
    message.save()
    MessageAttempt.objects.create(
        message=message,
        device=device,
        result="sim_failover",
        detail=f"Moved from SIM slot {current.slot_index} to SIM slot {alt.slot_index}",
    )
    DeviceEvent.objects.create(
        device=device,
        type="sms.sim_failover",
        payload={
            "message_id": str(message.id),
            "from_slot": current.slot_index,
            "to_slot": alt.slot_index,
        },
    )
    from apps.realtime.events import publish_message_updated

    publish_message_updated(message)
    return message


def maybe_failover_on_failure(message: Message) -> Message | None:
    """On send failure, try another device when HA is enabled."""
    if message.device is None:
        return None
    config = get_or_create_config(message.tenant)
    if not config.ha_enabled:
        return None
    result = route_message(
        tenant=message.tenant,
        to_number=message.to_number,
        mode=message.mode,
        project=message.project,
        exclude_device_ids={message.device_id},
    )
    if result.device is None:
        return None
    message.device = result.device
    message.sim_slot = result.sim_slot
    message.status = Message.Status.ASSIGNED
    message.next_retry_at = None
    message.error_code = ""
    message.error_message = ""
    message.save()
    MessageAttempt.objects.create(
        message=message,
        device=result.device,
        result="ha_reroute",
        detail="Re-routed after failure",
    )
    from apps.realtime.events import publish_message_updated

    publish_message_updated(message)
    return message
