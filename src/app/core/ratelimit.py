"""
Minimal in-memory sliding-window rate limiter with bounded memory.

Suitable for the single-process deployment used here. For multi-process or
multi-instance setups, back this with Redis instead.
"""
import threading
import time


class SlidingWindowLimiter:
    def __init__(self, max_attempts: int, window_seconds: int, max_keys: int = 10_000):
        self.max_attempts = max_attempts
        self.window = window_seconds
        self.max_keys = max_keys
        self._events: dict[str, list[float]] = {}
        self._lock = threading.Lock()
        self._last_prune = time.time()

    def _prune_locked(self, now: float) -> None:
        cutoff = now - self.window
        if now - self._last_prune >= min(self.window, 300) or len(self._events) > self.max_keys:
            expired = [k for k, ts in self._events.items() if not ts or ts[-1] <= cutoff]
            for k in expired:
                self._events.pop(k, None)
            if len(self._events) > self.max_keys:
                # Evict oldest keys first to guarantee bounded memory
                oldest = sorted(self._events.items(), key=lambda kv: kv[1][-1] if kv[1] else 0.0)
                for k, _ in oldest[: len(self._events) - self.max_keys]:
                    self._events.pop(k, None)
            self._last_prune = now

    def allow(self, key: str) -> bool:
        """Record an attempt and return True if it is allowed."""
        now = time.time()
        cutoff = now - self.window
        with self._lock:
            self._prune_locked(now)
            events = self._events.get(key)
            if events is None:
                self._events[key] = [now]
                return True
            events[:] = [t for t in events if t > cutoff]
            if not events:
                self._events[key] = [now]
                return True
            if len(events) >= self.max_attempts:
                return False
            events.append(now)
            return True

    def reset(self, key: str) -> None:
        with self._lock:
            self._events.pop(key, None)

    def clear(self) -> None:
        with self._lock:
            self._events.clear()
