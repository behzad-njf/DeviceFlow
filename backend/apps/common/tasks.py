from datetime import timedelta

from celery import shared_task
from django.conf import settings
from django.utils import timezone


@shared_task(name="common.prune_old_data")
def prune_old_data() -> dict:
    """Delete old rows on a daily schedule to keep the database small."""
    from apps.audit.models import AuditLog
    from apps.devices.models import DeviceEvent
    from apps.messaging.models import IdempotencyRecord, InboundMessage, Message
    from apps.webhooks.models import WebhookDelivery

    now = timezone.now()

    def cutoff(days_setting: str, default: int):
        days = int(getattr(settings, days_setting, default))
        return now - timedelta(days=max(1, days))

    audit_deleted, _ = AuditLog.objects.filter(
        created_at__lt=cutoff("RETENTION_AUDIT_DAYS", 90)
    ).delete()

    message_cutoff = cutoff("RETENTION_MESSAGE_DAYS", 90)
    finished_statuses = [
        Message.Status.SENT,
        Message.Status.DELIVERED,
        Message.Status.FAILED,
        Message.Status.CANCELLED,
        Message.Status.DEAD_LETTER,
    ]
    messages_deleted, _ = Message.objects.filter(
        status__in=finished_statuses,
        updated_at__lt=message_cutoff,
    ).delete()
    inbound_deleted, _ = InboundMessage.objects.filter(
        received_at__lt=message_cutoff
    ).delete()

    idempotency_deleted, _ = IdempotencyRecord.objects.filter(
        created_at__lt=cutoff("RETENTION_IDEMPOTENCY_DAYS", 7)
    ).delete()

    webhook_deleted, _ = WebhookDelivery.objects.filter(
        status__in=[WebhookDelivery.Status.SUCCESS, WebhookDelivery.Status.FAILED],
        created_at__lt=cutoff("RETENTION_WEBHOOK_DAYS", 30),
    ).delete()

    events_deleted, _ = DeviceEvent.objects.filter(
        created_at__lt=cutoff("RETENTION_DEVICE_EVENT_DAYS", 30)
    ).delete()

    return {
        "audit_logs": audit_deleted,
        "messages": messages_deleted,
        "inbound_messages": inbound_deleted,
        "idempotency_records": idempotency_deleted,
        "webhook_deliveries": webhook_deleted,
        "device_events": events_deleted,
    }
