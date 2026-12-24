import re
from django.core.exceptions import ValidationError
from django.utils.translation import gettext_lazy as _

UNIVERSITY_ID_REGEX = re.compile(r'^DBU[A-Za-z0-9_-]{4,20}$')


def validate_university_id(value):
    """
    Validates that a university ID begins with the institution prefix 'DBU'
    and matches allowable character and length requirements.
    """
    if not value:
        raise ValidationError(_("University ID is required."))
    
    val_str = str(value).strip()
    if not UNIVERSITY_ID_REGEX.match(val_str):
        raise ValidationError(
            _(
                "University ID must begin with 'DBU' followed by 4 to 20 alphanumeric characters, "
                "underscores, or hyphens (e.g., DBU20260001)."
            ),
            code='invalid_university_id'
        )


class ComplexPasswordValidator:
    """
    Validates that passwords meet university security policy:
    - Minimum length of 12 characters
    - At least 1 uppercase letter
    - At least 1 lowercase letter
    - At least 1 numeric digit
    - At least 1 special character
    - Not identical/similar to university ID or username
    """

    def __init__(self, min_length=12):
        self.min_length = min_length

    def validate(self, password, user=None):
        if not password or len(password) < self.min_length:
            raise ValidationError(
                _(f"This password is too short. It must contain at least {self.min_length} characters."),
                code='password_too_short',
            )

        if not re.search(r'[A-Z]', password):
            raise ValidationError(
                _("The password must contain at least one uppercase letter (A-Z)."),
                code='password_no_upper',
            )

        if not re.search(r'[a-z]', password):
            raise ValidationError(
                _("The password must contain at least one lowercase letter (a-z)."),
                code='password_no_lower',
            )

        if not re.search(r'\d', password):
            raise ValidationError(
                _("The password must contain at least one number (0-9)."),
                code='password_no_digit',
            )

        if not re.search(r'[!@#$%^&*(),.?":{}|<>_\-+=~/\[\]\\`]', password):
            raise ValidationError(
                _("The password must contain at least one special character (e.g. !@#$%^&*)."),
                code='password_no_special',
            )

        if user:
            uni_id = getattr(user, 'university_id', None)
            if uni_id and uni_id.lower() in password.lower():
                raise ValidationError(
                    _("The password cannot contain your University ID."),
                    code='password_contains_id',
                )
            if user.username and user.username.lower() in password.lower():
                raise ValidationError(
                    _("The password cannot contain your username."),
                    code='password_contains_username',
                )

    def get_help_text(self):
        return _(
            f"Your password must contain at least {self.min_length} characters, including uppercase, "
            "lowercase, numbers, and special characters."
        )
