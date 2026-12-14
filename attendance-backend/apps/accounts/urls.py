from django.urls import path
from rest_framework_simplejwt.views import TokenRefreshView
from .views import (
    LoginView,
    LogoutView,
    UserProfileView,
    ChangePasswordView,
    PasswordResetRequestView,
    PasswordResetConfirmView,
    BiometricPolicyView,
    UserProvisionView,
    DeviceSessionListView,
    # Phase 2 Admin views
    AdminUserListView,
    AdminUserDetailView,
    AdminUserActivateView,
    AdminUserDeactivateView,
    AdminUserResetPasswordView,
    AdminDashboardStatsView,
)

urlpatterns = [
    # ── Authentication ───────────────────────────────────────────────
    path('auth/login/', LoginView.as_view(), name='auth-login'),
    path('auth/refresh/', TokenRefreshView.as_view(), name='auth-refresh'),
    path('auth/logout/', LogoutView.as_view(), name='auth-logout'),
    path('auth/change-password/', ChangePasswordView.as_view(), name='auth-change-password'),
    path('auth/password-reset/request/', PasswordResetRequestView.as_view(), name='auth-password-reset-request'),
    path('auth/password-reset/confirm/', PasswordResetConfirmView.as_view(), name='auth-password-reset-confirm'),
    path('auth/me/', UserProfileView.as_view(), name='auth-me'),
    path('auth/biometric-policy/', BiometricPolicyView.as_view(), name='auth-biometric-policy'),
    path('auth/provision/', UserProvisionView.as_view(), name='auth-provision'),
    path('auth/sessions/', DeviceSessionListView.as_view(), name='auth-sessions'),

    # ── Backwards compatibility ──────────────────────────────────────
    path('users/me/', UserProfileView.as_view(), name='users-me'),

    # ── Phase 2: Admin user management ──────────────────────────────
    path('admin/dashboard/stats/', AdminDashboardStatsView.as_view(), name='admin-dashboard-stats'),
    path('admin/users/', AdminUserListView.as_view(), name='admin-users-list'),
    path('admin/users/<int:pk>/', AdminUserDetailView.as_view(), name='admin-user-detail'),
    path('admin/users/<int:pk>/activate/', AdminUserActivateView.as_view(), name='admin-user-activate'),
    path('admin/users/<int:pk>/deactivate/', AdminUserDeactivateView.as_view(), name='admin-user-deactivate'),
    path('admin/users/<int:pk>/reset-password/', AdminUserResetPasswordView.as_view(), name='admin-user-reset-password'),
]
