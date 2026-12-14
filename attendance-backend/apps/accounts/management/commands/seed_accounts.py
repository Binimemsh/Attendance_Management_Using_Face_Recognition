from django.core.management.base import BaseCommand
from apps.accounts.models import User, StudentProfile, LecturerProfile, AdminProfile


class Command(BaseCommand):
    help = 'Seeds initial administrative, lecturer, and student test accounts with DBU identifiers.'

    def handle(self, *args, **options):
        # 1. Admin
        admin_id = 'DBU2026ADMIN1'
        if not User.objects.filter(university_id=admin_id).exists():
            admin_user = User.objects.create(
                university_id=admin_id,
                username=admin_id,
                email='admin@dbu.edu.et',
                first_name='Admin',
                last_name='Officer',
                role='ADMIN',
                is_staff=True,
                is_superuser=True,
            )
            admin_user.set_password('AdminPass1234!')
            admin_user.save()
            AdminProfile.objects.create(
                user=admin_user,
                admin_id=admin_id,
                department='Information Technology',
                permission_level='SUPER_ADMIN',
            )
            self.stdout.write(self.style.SUCCESS(f'Created Admin account: {admin_id}'))
        else:
            self.stdout.write(f'Admin {admin_id} already exists.')

        # 2. Lecturer
        lecturer_id = 'DBU2026TECH1'
        if not User.objects.filter(university_id=lecturer_id).exists():
            lect_user = User.objects.create(
                university_id=lecturer_id,
                username=lecturer_id,
                email='lecturer@dbu.edu.et',
                first_name='Abebe',
                last_name='Kebede',
                role='LECTURER',
            )
            lect_user.set_password('LecturerPass1234!')
            lect_user.save()
            LecturerProfile.objects.create(
                user=lect_user,
                staff_id=lecturer_id,
                department='Computer Science',
                designation='Assistant Professor',
            )
            self.stdout.write(self.style.SUCCESS(f'Created Lecturer account: {lecturer_id}'))
        else:
            self.stdout.write(f'Lecturer {lecturer_id} already exists.')

        # 3. Student
        student_id = 'DBU2026STUD1'
        if not User.objects.filter(university_id=student_id).exists():
            stud_user = User.objects.create(
                university_id=student_id,
                username=student_id,
                email='student@dbu.edu.et',
                first_name='Dawit',
                last_name='Haile',
                role='STUDENT',
            )
            stud_user.set_password('StudentPass1234!')
            stud_user.save()
            StudentProfile.objects.create(
                user=stud_user,
                student_id=student_id,
                department='Computer Science',
                admission_year=2026,
                status='ACTIVE',
            )
            self.stdout.write(self.style.SUCCESS(f'Created Student account: {student_id}'))
        else:
            self.stdout.write(f'Student {student_id} already exists.')
