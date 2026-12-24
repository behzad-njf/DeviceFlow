from drf_spectacular.extensions import OpenApiAuthenticationExtension


class DeviceTokenAuthenticationScheme(OpenApiAuthenticationExtension):
    target_class = "apps.devices.authentication.DeviceTokenAuthentication"
    name = "DeviceTokenAuth"

    def get_security_definition(self, auto_schema):
        return {
            "type": "apiKey",
            "in": "header",
            "name": "Authorization",
            "description": "Use `Authorization: Device <device_token>` (Android agent).",
        }
