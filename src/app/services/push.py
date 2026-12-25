import json
from typing import Optional
from urllib.parse import urlparse
from pywebpush import webpush, WebPushException

from app.core.config import settings
from app.models.push_subscription import PushSubscription

_ALLOWED_PUSH_HOSTS = {
    "fcm.googleapis.com",
    "android.googleapis.com",
    "updates.push.services.mozilla.com",
    "web.push.apple.com",
}
_ALLOWED_PUSH_SUFFIXES = (
    ".push.services.mozilla.com",
    ".push.apple.com",
    ".notify.windows.com",
    ".push.samsungosp.com",
)


def is_allowed_push_endpoint(endpoint: str) -> bool:
    """Allow only standard HTTPS Web Push provider endpoints (blocks SSRF)."""
    if not endpoint or len(endpoint) > 2048:
        return False
    try:
        parsed = urlparse(endpoint)
    except ValueError:
        return False
    if parsed.scheme != "https" or not parsed.hostname:
        return False
    if parsed.username or parsed.password:
        return False
    if parsed.port not in (None, 443):
        return False
    host = parsed.hostname.lower().rstrip(".")
    if host in _ALLOWED_PUSH_HOSTS:
        return True
    return any(host.endswith(suffix) for suffix in _ALLOWED_PUSH_SUFFIXES)


def send_push_notification(db, user_id: int, title: str, body: str, url: Optional[str] = None):
    """Send a push notification to all subscriptions of a user.
    Silently ignores errors per subscription.
    """
    if not settings.vapid_public_key or not settings.vapid_private_key:
        # Push is not configured
        return

    subs = db.query(PushSubscription).filter(PushSubscription.user_id == user_id).all()
    payload = {
        "title": title,
        "body": body,
    }
    if url:
        payload["url"] = url

    for sub in subs:
        if not is_allowed_push_endpoint(sub.endpoint):
            continue
        try:
            webpush(
                subscription_info={
                    "endpoint": sub.endpoint,
                    "keys": {"p256dh": sub.p256dh, "auth": sub.auth},
                },
                data=json.dumps(payload),
                vapid_private_key=settings.vapid_private_key,
                vapid_claims={"sub": settings.vapid_subject},
            )
        except WebPushException:
            # Remove invalid subscription
            db.delete(sub)
            db.commit()
        except Exception:
            # Ignore other errors to avoid breaking the flow
            continue
