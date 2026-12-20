from django.contrib import admin
from .models import AuditLog


@admin.register(AuditLog)
class AuditLogAdmin(admin.ModelAdmin):
    list_display = ['timestamp', 'actor', 'action', 'target_model', 'target_repr', 'ip_address']
    list_filter = ['action', 'target_model']
    search_fields = ['actor__university_id', 'action', 'target_repr']
    readonly_fields = ['actor', 'action', 'target_model', 'target_id', 'target_repr',
                       'metadata', 'ip_address', 'timestamp']
    ordering = ['-timestamp']

    def has_add_permission(self, request):
        return False

    def has_change_permission(self, request, obj=None):
        return False

    def has_delete_permission(self, request, obj=None):
        return False
