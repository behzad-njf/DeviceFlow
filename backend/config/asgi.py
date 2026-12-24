"""
ASGI config for DeviceFlow (HTTP + WebSocket).
"""
import os

from channels.auth import AuthMiddlewareStack
from channels.routing import ProtocolTypeRouter, URLRouter
from django.core.asgi import get_asgi_application

os.environ.setdefault("DJANGO_SETTINGS_MODULE", "config.settings.local")

django_asgi_app = get_asgi_application()

from apps.realtime.routing import websocket_urlpatterns  # noqa: E402

application = ProtocolTypeRouter(
    {
        "http": django_asgi_app,
        # Dashboard sockets check the Origin header in routing.py. Agent sockets
        # use a device token and come from a native app without an Origin header.
        "websocket": AuthMiddlewareStack(URLRouter(websocket_urlpatterns)),
    }
)
