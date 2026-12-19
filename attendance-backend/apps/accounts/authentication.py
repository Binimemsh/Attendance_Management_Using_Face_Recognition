from rest_framework_simplejwt.authentication import JWTAuthentication
from rest_framework_simplejwt.exceptions import AuthenticationFailed


class PasswordAwareJWTAuthentication(JWTAuthentication):
    ALLOWED_TEMPORARY_PATHS = (
        '/api/v1/auth/me/',
        '/api/v1/auth/logout/',
        '/api/v1/auth/refresh/',
        '/api/v1/auth/change-password/',
        '/api/v1/auth/first-login/change-password/',
    )

    def authenticate(self, request):
        result = super().authenticate(request)
        if result is None:
            return None
        user, validated_token = result
        if getattr(user, 'must_change_password', False):
            path = request.path
            if not any(path.startswith(allowed) for allowed in self.ALLOWED_TEMPORARY_PATHS):
                raise AuthenticationFailed(
                    'Password change is required before accessing this resource.',
                    code='password_change_required'
                )
        return user, validated_token
