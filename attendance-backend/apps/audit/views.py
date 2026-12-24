from rest_framework import viewsets, filters
from rest_framework.permissions import IsAuthenticated
from apps.accounts.permissions import IsAdminRole
from .models import AuditLog
from .serializers import AuditLogSerializer


class AuditLogViewSet(viewsets.ReadOnlyModelViewSet):
    """Read-only audit log access for administrators."""
    queryset = AuditLog.objects.select_related('actor').all()
    serializer_class = AuditLogSerializer
    permission_classes = [IsAuthenticated, IsAdminRole]
    filter_backends = [filters.SearchFilter, filters.OrderingFilter]
    search_fields = ['actor__university_id', 'action', 'target_model', 'target_repr']
    ordering_fields = ['timestamp', 'action']
    ordering = ['-timestamp']
