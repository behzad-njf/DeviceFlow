"""OTA agent release helpers."""
from __future__ import annotations

import hashlib

from django.db.models import Q

from apps.devices.models import AgentRelease, Device, DeviceCommand
from apps.devices.services.commands import CommandService


def release_applies_to(release: AgentRelease, device: Device) -> bool:
    """True when a release is active and targets this device."""
    if not release.is_active:
        return False
    targets = list(release.target_devices.all())
    if targets:
        return any(target.id == device.id for target in targets)
    percent = max(0, min(100, int(release.rollout_percent or 0)))
    if percent >= 100:
        return True
    if percent <= 0:
        return False
    digest = hashlib.sha256(f"{release.id}:{device.id}".encode()).hexdigest()
    bucket = int(digest[:8], 16) % 100
    return bucket < percent


def latest_release(*, tenant, device: Device | None = None) -> AgentRelease | None:
    release = (
        AgentRelease.objects.filter(is_active=True)
        .filter(Q(tenant=tenant) | Q(tenant__isnull=True))
        .prefetch_related("target_devices")
        .order_by("-created_at")
        .first()
    )
    if release is None or device is None:
        return release
    # Do not fall back to an older release when the newest one does not
    # target this device: that would offer a downgrade.
    if not release_applies_to(release, device):
        return None
    return release


def enqueue_ota(*, device: Device, release: AgentRelease, user=None, request=None):
    url = release.resolved_download_url(request)
    return CommandService.enqueue(
        device=device,
        action=DeviceCommand.Action.INSTALL_UPDATE,
        params={
            "version": release.version,
            "download_url": url,
            "checksum_sha256": release.checksum_sha256,
            "release_id": str(release.id),
        },
        user=user,
    )


def serialize_release(release: AgentRelease, request=None) -> dict:
    return {
        "id": str(release.id),
        "version": release.version,
        "changelog": release.changelog,
        "checksum_sha256": release.checksum_sha256,
        "download_url": release.resolved_download_url(request),
        "is_active": release.is_active,
        "rollout_percent": release.rollout_percent,
        "target_device_ids": [str(d.id) for d in release.target_devices.all()],
        "created_at": release.created_at,
    }


def sha256_file(path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()
