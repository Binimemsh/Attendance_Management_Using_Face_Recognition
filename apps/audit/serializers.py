from rest_framework import serializers
from .models import AuditLog


class AuditLogSerializer(serializers.ModelSerializer):
    actor_id = serializers.CharField(source='actor.university_id', read_only=True, default=None)
    actor_name = serializers.SerializerMethodField()

    class Meta:
        model = AuditLog
        fields = ['id', 'actor_id', 'actor_name', 'action', 'target_model',
                  'target_id', 'target_repr', 'metadata', 'ip_address', 'timestamp']
        read_only_fields = fields

    def get_actor_name(self, obj):
        if obj.actor:
            return f"{obj.actor.first_name} {obj.actor.last_name}".strip() or obj.actor.university_id
        return 'System'
