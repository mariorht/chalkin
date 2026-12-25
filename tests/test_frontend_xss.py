"""
Static regression guard for front-end XSS.

The backend test suite cannot see template rendering, so this heuristic check
scans templates and shared JS for user-controlled fields interpolated into HTML
without being wrapped in ``escapeHtml(...)``.

It is intentionally conservative: known-safe contexts (textContent, canvas,
download filenames, locally generated values, etc.) are allowlisted. A failure
means a user-controlled value reaches an HTML sink unescaped.
"""
import re
from pathlib import Path

STATIC_DIR = Path(__file__).resolve().parents[1] / "src" / "app" / "static"

FILES = sorted((STATIC_DIR / "templates").glob("*.html")) + sorted(
    (STATIC_DIR / "js").glob("*.js")
)

# Fields whose values originate from user input (username, session title, gym
# name, grade label, etc.).
USER_FIELDS = (
    "username|user_username|friend_username|gym_name|home_gym_name|gym_location|"
    "title|subtitle|notes|label|grade_label|max_grade_label|display_name|"
    "color_hex|location|description|email|climb_name|workout_name"
)
INTERPOLATION_RE = re.compile(r"\$\{([^}]+)\}")
USER_FIELD_RE = re.compile(r"\.(" + USER_FIELDS + r")\b")

# Per-expression safe wrappers (evaluated on EACH ${...} individually so one
# escapeHtml() on a line cannot mask a second unescaped interpolation).
SAFE_EXPR_RE = re.compile(
    r"escapeHtml\(|encodeURIComponent\(|Number\(|renderAvatar\(|JSON\.stringify\(|"
    r"parseInt\(|parseFloat\(|weeks\[|w\.label"
)

# Line-level contexts that are never HTML sinks.
SAFE_LINE_RE = re.compile(
    r"textContent|window\.location|\.dataset|\.download|fillText|canvas|"
    r"console\.|alert\(|confirm\("
)


def find_unescaped_interpolations():
    findings = []
    for path in FILES:
        for lineno, line in enumerate(
            path.read_text(encoding="utf-8").splitlines(), 1
        ):
            if SAFE_LINE_RE.search(line):
                continue
            for match in INTERPOLATION_RE.finditer(line):
                expr = match.group(1)
                if USER_FIELD_RE.search(expr) and not SAFE_EXPR_RE.search(expr):
                    findings.append(f"{path.relative_to(STATIC_DIR)}:{lineno}: ${{{expr}}}")
    return findings


def test_no_unescaped_user_fields_in_html_sinks():
    findings = find_unescaped_interpolations()
    assert findings == [], (
        "User-controlled fields interpolated into HTML without escapeHtml(): "
        + ", ".join(findings)
    )


def test_no_quote_unsafe_escape_html_override():
    """Ensure no template shadows escapeHtml with a div.textContent/innerHTML helper
    that fails to escape single/double quotes inside HTML attributes."""
    unsafe_re = re.compile(r"function\s+escapeHtml\b[\s\S]{0,200}innerHTML", re.MULTILINE)
    offenders = [
        str(p.relative_to(STATIC_DIR))
        for p in FILES
        if unsafe_re.search(p.read_text(encoding="utf-8"))
    ]
    assert offenders == [], f"Quote-unsafe escapeHtml override in: {', '.join(offenders)}"
