from __future__ import annotations

import asyncio
import smtplib
import ssl
from email.message import EmailMessage
from email.utils import formataddr

from app.config import Settings


def _send_smtp_sync(
    settings: Settings,
    to_email: str,
    subject: str,
    body_text: str,
) -> None:
    from_email = (settings.smtp_from_email or settings.smtp_username).strip()
    msg = EmailMessage()
    msg["From"] = formataddr(("PetPulse", from_email))
    msg["To"] = to_email
    msg["Subject"] = subject
    msg.set_content(body_text)

    if settings.smtp_use_ssl:
        ctx = ssl.create_default_context()
        with smtplib.SMTP_SSL(
            settings.smtp_host.strip(),
            settings.smtp_port,
            context=ctx,
            timeout=20,
        ) as server:
            if settings.smtp_username:
                server.login(settings.smtp_username, settings.smtp_password)
            server.send_message(msg)
    else:
        with smtplib.SMTP(
            settings.smtp_host.strip(),
            settings.smtp_port,
            timeout=20,
        ) as server:
            server.ehlo()
            if settings.smtp_use_tls:
                ctx = ssl.create_default_context()
                server.starttls(context=ctx)
                server.ehlo()
            if settings.smtp_username:
                server.login(settings.smtp_username, settings.smtp_password)
            server.send_message(msg)


async def send_password_reset_email(
    settings: Settings,
    to_email: str,
    code: str,
) -> None:
    subject = "PetPulse — код восстановления пароля"
    body = (
        f"Ваш одноразовый код для сброса пароля в PetPulse: {code}\n\n"
        f"Код действителен {settings.password_reset_ttl_minutes} минут.\n"
        "Если вы не запрашивали сброс пароля, просто проигнорируйте это письмо."
    )
    await asyncio.to_thread(_send_smtp_sync, settings, to_email, subject, body)
