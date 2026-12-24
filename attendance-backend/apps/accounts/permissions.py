from rest_framework.permissions import BasePermission


class PasswordChangeComplete(BasePermission):
    """Prevents a restricted temporary session from accessing normal APIs."""
    def has_permission(self, request, view):
        return bool(
            request.user and request.user.is_authenticated
            and not getattr(request.user, 'must_change_password', False)
        )


class IsAdminRole(BasePermission):
    """Allows access only to authenticated users with ADMIN role."""
    def has_permission(self, request, view):
        return bool(
            request.user and
            request.user.is_authenticated and
            (request.user.role == 'ADMIN' or request.user.is_superuser)
        )


class IsDepartmentHeadRole(BasePermission):
    """Allows access only to Department Head accounts; never grants admin rights."""
    def has_permission(self, request, view):
        return bool(
            request.user and request.user.is_authenticated
            and request.user.role == 'DEPARTMENT_HEAD'
        )


class IsLecturerRole(BasePermission):
    """Allows access only to authenticated users with LECTURER role."""
    def has_permission(self, request, view):
        return bool(
            request.user and
            request.user.is_authenticated and
            request.user.role == 'LECTURER'
        )


class IsStudentRole(BasePermission):
    """Allows access only to authenticated users with STUDENT role."""
    def has_permission(self, request, view):
        return bool(
            request.user and
            request.user.is_authenticated and
            request.user.is_active and
            request.user.role == 'STUDENT' and
            hasattr(request.user, 'student_profile')
        )


class IsAdminOrLecturer(BasePermission):
    """Allows access to users who are either ADMIN or LECTURER."""
    def has_permission(self, request, view):
        return bool(
            request.user and
            request.user.is_authenticated and
            (request.user.role in ('ADMIN', 'LECTURER') or request.user.is_superuser)
        )
