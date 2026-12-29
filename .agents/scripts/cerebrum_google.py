"""Read-only Google source access for the local Cerebrum CLI."""

from __future__ import annotations

import base64
import hashlib
import json
import posixpath
import re
import secrets
import ssl
import time
import zipfile
import urllib.error
import urllib.parse
import urllib.request
import webbrowser
from datetime import datetime, timedelta, timezone
from html.parser import HTMLParser
from http.server import BaseHTTPRequestHandler, HTTPServer
from io import BytesIO
from pathlib import Path
from xml.etree import ElementTree

CONFIG_DIR = Path.home() / ".config" / "athena" / "cerebrum"
CONFIG_PATH = CONFIG_DIR / "config.json"
TOKEN_PATH = CONFIG_DIR / "token.json"
SCOPES = {
    "https://www.googleapis.com/auth/gmail.readonly",
    "https://www.googleapis.com/auth/drive.readonly",
    "https://www.googleapis.com/auth/spreadsheets",
}
GMAIL_API = "https://gmail.googleapis.com/gmail/v1/users/me"
DRIVE_API = "https://www.googleapis.com/drive/v3/files"
SHEETS_API = "https://sheets.googleapis.com/v4/spreadsheets"


class GoogleError(ValueError):
    pass


def save_private_json(path: Path, payload: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.parent.chmod(0o700)
    path.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")
    path.chmod(0o600)


def load_config() -> dict:
    try:
        config = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
    except FileNotFoundError as exc:
        raise GoogleError(
            "Google read access is not configured. Run `cerebrum google configure --oauth-client <client.json>`."
        ) from exc
    except json.JSONDecodeError as exc:
        raise GoogleError(f"Invalid Google configuration at {CONFIG_PATH}.") from exc
    if not config.get("oauth_client_file"):
        raise GoogleError(f"Google configuration at {CONFIG_PATH} has no OAuth client file.")
    return config


def load_oauth_client(config: dict) -> dict:
    client_path = Path(config["oauth_client_file"]).expanduser()
    try:
        raw = json.loads(client_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise GoogleError(f"Cannot read the configured OAuth Desktop client file at {client_path}.") from exc
    client = raw.get("installed")
    if not client or not client.get("client_id") or not client.get("token_uri"):
        raise GoogleError("OAuth client JSON must be a Google OAuth Desktop client with client_id and token_uri.")
    return client


def request_bytes(url: str, *, method: str = "GET", data: bytes | None = None,
                  headers: dict[str, str] | None = None) -> bytes:
    request = urllib.request.Request(url, data=data, headers=headers or {}, method=method)
    cafile = ssl.get_default_verify_paths().cafile
    tls_context = None
    if (not cafile or not Path(cafile).is_file()) and Path("/etc/ssl/cert.pem").is_file():
        tls_context = ssl.create_default_context(cafile="/etc/ssl/cert.pem")
    try:
        with urllib.request.urlopen(request, timeout=30, context=tls_context) as response:
            return response.read()
    except urllib.error.HTTPError as exc:
        detail = exc.read().decode("utf-8", errors="replace")
        try:
            detail = json.loads(detail).get("error", {}).get("message", detail)
        except (AttributeError, json.JSONDecodeError):
            pass
        raise GoogleError(f"Google API returned HTTP {exc.code}: {detail}") from exc
    except urllib.error.URLError as exc:
        raise GoogleError(f"Could not reach Google APIs: {exc.reason}") from exc


def request_json(url: str, *, method: str = "GET", data: dict | None = None,
                 headers: dict[str, str] | None = None) -> dict:
    body = None if data is None else json.dumps(data).encode("utf-8")
    request_headers = {"Accept": "application/json", **(headers or {})}
    if body is not None:
        request_headers["Content-Type"] = "application/json"
    raw = request_bytes(url, method=method, data=body, headers=request_headers)
    return json.loads(raw) if raw else {}


def request_form(url: str, data: dict) -> dict:
    body = urllib.parse.urlencode(data).encode("utf-8")
    raw = request_bytes(url, method="POST", data=body, headers={
        "Accept": "application/json",
        "Content-Type": "application/x-www-form-urlencoded",
    })
    return json.loads(raw)


def current_token(*, reauthorize: bool = False) -> str:
    config = load_config()
    token: dict = {}
    if TOKEN_PATH.exists():
        try:
            token = json.loads(TOKEN_PATH.read_text(encoding="utf-8"))
        except json.JSONDecodeError as exc:
            raise GoogleError(f"Invalid OAuth token at {TOKEN_PATH}; run `cerebrum google auth` again.") from exc
    granted = set(token.get("scope", "").split())
    missing = SCOPES - granted
    if not reauthorize and missing:
        raise GoogleError("Required Gmail/Drive read or Google Sheets access scopes are missing. Run `cerebrum google auth` to review them.")
    if not reauthorize and token.get("access_token") and token.get("expires_at", 0) > time.time() + 60:
        return token["access_token"]

    client = load_oauth_client(config)
    if not reauthorize and token.get("refresh_token"):
        refreshed = request_form(client["token_uri"], {
            "client_id": client["client_id"],
            "client_secret": client.get("client_secret", ""),
            "refresh_token": token["refresh_token"],
            "grant_type": "refresh_token",
        })
        token.update(refreshed)
        token["scope"] = refreshed.get("scope") or " ".join(sorted(granted))
        token["refresh_token"] = token.get("refresh_token") or refreshed.get("refresh_token")
        token["expires_at"] = time.time() + int(token.get("expires_in", 3600))
        if SCOPES - set(token["scope"].split()):
            raise GoogleError("The saved OAuth token lacks required Gmail/Drive read or Google Sheets scopes. Run `cerebrum google auth`.")
        save_private_json(TOKEN_PATH, token)
        return token["access_token"]

    verifier = secrets.token_urlsafe(64)
    challenge = base64.urlsafe_b64encode(hashlib.sha256(verifier.encode()).digest()).rstrip(b"=").decode("ascii")
    state = secrets.token_urlsafe(24)
    received: dict[str, str] = {}

    class CallbackHandler(BaseHTTPRequestHandler):
        def do_GET(self) -> None:  # noqa: N802 - BaseHTTPRequestHandler API
            query = urllib.parse.parse_qs(urllib.parse.urlparse(self.path).query)
            received["code"] = query.get("code", [""])[0]
            received["state"] = query.get("state", [""])[0]
            received["error"] = query.get("error", [""])[0]
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.end_headers()
            self.wfile.write(b"<p>Google authorization received. You can close this tab.</p>")

        def log_message(self, *_args) -> None:
            return

    server = HTTPServer(("127.0.0.1", 0), CallbackHandler)
    server.timeout = 240
    redirect_uri = f"http://127.0.0.1:{server.server_port}/"
    auth_uri = client.get("auth_uri", "https://accounts.google.com/o/oauth2/v2/auth")
    auth_url = auth_uri + "?" + urllib.parse.urlencode({
        "client_id": client["client_id"],
        "redirect_uri": redirect_uri,
        "response_type": "code",
        "scope": " ".join(sorted(SCOPES)),
        "access_type": "offline",
        "prompt": "consent",
        "state": state,
        "code_challenge": challenge,
        "code_challenge_method": "S256",
    })
    print("Google consent will request read-only Gmail/Drive access and Google Sheets read/write access.", flush=True)
    if not webbrowser.open(auth_url):
        print(f"Open this Google authorization URL:\n{auth_url}", flush=True)
    server.handle_request()
    server.server_close()
    if received.get("error"):
        raise GoogleError(f"Google authorization failed: {received['error']}")
    if received.get("state") != state or not received.get("code"):
        raise GoogleError("Google authorization did not return a valid code. Run `cerebrum google auth` again.")
    token = request_form(client["token_uri"], {
        "client_id": client["client_id"],
        "client_secret": client.get("client_secret", ""),
        "code": received["code"],
        "code_verifier": verifier,
        "grant_type": "authorization_code",
        "redirect_uri": redirect_uri,
    })
    token["scope"] = token.get("scope", " ".join(sorted(SCOPES)))
    token["expires_at"] = time.time() + int(token.get("expires_in", 3600))
    if SCOPES - set(token["scope"].split()):
        raise GoogleError("Google did not grant all requested Gmail/Drive/Sheets scopes.")
    save_private_json(TOKEN_PATH, token)
    return token["access_token"]


def google_request(url: str, *, method: str = "GET", data: dict | None = None) -> dict:
    token = current_token()
    return request_json(url, method=method, data=data, headers={"Authorization": f"Bearer {token}"})


def configure(oauth_client_file: str) -> None:
    client_path = Path(oauth_client_file).expanduser().resolve()
    if not client_path.is_file():
        raise GoogleError(f"OAuth Desktop client JSON not found at {client_path}.")
    save_private_json(CONFIG_PATH, {"oauth_client_file": str(client_path)})
    print(f"Configured OAuth client path in {CONFIG_PATH}; client contents were not copied.")


def authorize() -> None:
    current_token(reauthorize=True)
    print("Google authorization saved outside the repositories.")


def search_mail(query: str, limit: int) -> list[dict[str, str]]:
    count = min(max(limit, 1), 50)
    params = urllib.parse.urlencode({"q": query, "maxResults": count})
    result = google_request(f"{GMAIL_API}/messages?{params}")
    emails = []
    for item in result.get("messages", []):
        get_params = urllib.parse.urlencode({
            "format": "metadata",
            "metadataHeaders": ["From", "To", "Subject", "Date"],
        }, doseq=True)
        message = google_request(f"{GMAIL_API}/messages/{urllib.parse.quote(item['id'])}?{get_params}")
        headers = {h["name"].casefold(): h["value"] for h in message.get("payload", {}).get("headers", [])}
        try:
            timestamp = datetime.fromtimestamp(int(message.get("internalDate", "0")) / 1000, timezone.utc).isoformat()
        except (ValueError, OverflowError):
            timestamp = "unknown"
        emails.append({
            "id": message.get("id", ""),
            "thread_id": message.get("threadId", ""),
            "from": headers.get("from", ""),
            "to": headers.get("to", ""),
            "subject": headers.get("subject", ""),
            "date": timestamp,
            "snippet": message.get("snippet", ""),
            "url": f"https://mail.google.com/mail/u/0/#all/{message.get('threadId', '')}",
        })
    return emails


class PlainText(HTMLParser):
    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self.parts: list[str] = []

    def handle_data(self, data: str) -> None:
        self.parts.append(data)


def decode_message_part(payload: dict) -> str:
    body = payload.get("body", {})
    data = body.get("data")
    if data:
        padded = data + "=" * (-len(data) % 4)
        decoded = base64.urlsafe_b64decode(padded).decode("utf-8", errors="replace")
        if payload.get("mimeType") == "text/html":
            parser = PlainText()
            parser.feed(decoded)
            return "".join(parser.parts)
        return decoded
    return ""


def message_text(payload: dict) -> str:
    parts = payload.get("parts", [])
    if not parts:
        return decode_message_part(payload)
    plain = [message_text(part) for part in parts if part.get("mimeType") == "text/plain"]
    text = "\n".join(part for part in plain if part.strip())
    if text:
        return text
    return "\n".join(part for part in (message_text(p) for p in parts) if part.strip())


def read_thread(thread_id: str) -> list[dict[str, str]]:
    encoded_id = urllib.parse.quote(thread_id, safe="")
    thread = google_request(f"{GMAIL_API}/threads/{encoded_id}?format=full")
    messages = []
    for message in thread.get("messages", []):
        headers = {h["name"].casefold(): h["value"] for h in message.get("payload", {}).get("headers", [])}
        text = message_text(message.get("payload", {}))[:20000]
        messages.append({
            "id": message.get("id", ""),
            "date": headers.get("date", ""),
            "from": headers.get("from", ""),
            "to": headers.get("to", ""),
            "subject": headers.get("subject", ""),
            "body": text,
            "url": f"https://mail.google.com/mail/u/0/#all/{thread_id}",
        })
    return messages


def search_drive(query: str, limit: int) -> list[dict[str, str]]:
    term = query.replace("\\", "\\\\").replace("'", "\\'")
    drive_query = f"trashed = false and (name contains '{term}' or fullText contains '{term}')"
    params = urllib.parse.urlencode({
        "q": drive_query,
        "pageSize": min(max(limit, 1), 100),
        "orderBy": "modifiedTime desc",
        "fields": "files(id,name,mimeType,modifiedTime,webViewLink)",
    })
    result = google_request(f"{DRIVE_API}?{params}")
    return result.get("files", [])


def list_drive_folder(folder_id: str, limit: int) -> list[dict[str, str]]:
    escaped_id = folder_id.replace("\\", "\\\\").replace("'", "\\'")
    params = urllib.parse.urlencode({
        "q": f"'{escaped_id}' in parents and trashed = false",
        "pageSize": min(max(limit, 1), 100),
        "orderBy": "name",
        "fields": "files(id,name,mimeType,modifiedTime,webViewLink)",
    })
    return google_request(f"{DRIVE_API}?{params}").get("files", [])


def read_document(file_id: str) -> tuple[dict, str]:
    encoded_id = urllib.parse.quote(file_id, safe="")
    metadata_params = urllib.parse.urlencode({"fields": "id,name,mimeType,modifiedTime,webViewLink"})
    metadata = google_request(f"{DRIVE_API}/{encoded_id}?{metadata_params}")
    if metadata.get("mimeType") != "application/vnd.google-apps.document":
        raise GoogleError("Only native Google Docs are supported here; use `cerebrum drive sheet` for a spreadsheet.")
    export_url = f"{DRIVE_API}/{encoded_id}/export?mimeType=text%2Fplain"
    raw = request_bytes(export_url, headers={"Authorization": f"Bearer {current_token()}"})
    return metadata, raw.decode("utf-8", errors="replace")


def read_sheet(spreadsheet_id: str, sheet_name: str, cell_range: str,
               value_render_option: str = "FORMATTED_VALUE") -> dict:
    encoded_id = urllib.parse.quote(spreadsheet_id, safe="")
    metadata_params = urllib.parse.urlencode({"fields": "id,name,mimeType,modifiedTime,webViewLink"})
    metadata = google_request(f"{DRIVE_API}/{encoded_id}?{metadata_params}")
    if metadata.get("mimeType") == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet":
        raw = request_bytes(
            f"{DRIVE_API}/{encoded_id}?alt=media",
            headers={"Authorization": f"Bearer {current_token()}"},
        )
        values = read_xlsx_values(raw, sheet_name, cell_range)
        return {"range": f"'{sheet_name}'!{cell_range}", "values": values,
                "file": metadata.get("name"), "webViewLink": metadata.get("webViewLink")}
    if metadata.get("mimeType") != "application/vnd.google-apps.spreadsheet":
        raise GoogleError("The Drive file is not a native Google Sheet or an .xlsx workbook.")
    escaped_name = sheet_name.replace("'", "''")
    a1_range = f"'{escaped_name}'!{cell_range}"
    encoded_range = urllib.parse.quote(a1_range, safe="!:'")
    params = urllib.parse.urlencode({"valueRenderOption": value_render_option})
    return google_request(f"{SHEETS_API}/{encoded_id}/values/{encoded_range}?{params}")


def sheet_range_size(cell_range: str) -> tuple[int, int]:
    """Return rows and columns in one explicit, bounded A1 cell range."""
    match = re.fullmatch(r"\$?([A-Z]{1,3})\$?(\d+)(?::\$?([A-Z]{1,3})\$?(\d+))?", cell_range.upper())
    if not match:
        raise GoogleError("Use an explicit cell range such as A2 or A2:C4; whole columns and rows are not allowed.")
    start_col, start_row = column_number(match.group(1)), int(match.group(2))
    end_col = column_number(match.group(3) or match.group(1))
    end_row = int(match.group(4) or match.group(2))
    if start_row < 1 or end_row < start_row or end_col < start_col:
        raise GoogleError(f"Invalid cell range {cell_range!r}: its end must follow its start.")
    rows, columns = end_row - start_row + 1, end_col - start_col + 1
    if rows * columns > 1000:
        raise GoogleError("A single CLI write is limited to 1,000 cells.")
    return rows, columns


def sheet_range_bounds(cell_range: str) -> tuple[int, int, int, int]:
    match = re.fullmatch(r"\$?([A-Z]{1,3})\$?(\d+)(?::\$?([A-Z]{1,3})\$?(\d+))?", cell_range.upper())
    if not match:
        raise GoogleError("Use an explicit cell range such as A2 or A2:C4; whole columns and rows are not allowed.")
    start_col, start_row = column_number(match.group(1)) - 1, int(match.group(2)) - 1
    end_col = column_number(match.group(3) or match.group(1))
    end_row = int(match.group(4) or match.group(2))
    return start_row, start_col, end_row, end_col


def latest_revision_id(spreadsheet_id: str) -> str:
    encoded_id = urllib.parse.quote(spreadsheet_id, safe="")
    page_token = ""
    latest: tuple[str, str] | None = None
    while True:
        query = {"pageSize": "1000", "fields": "revisions(id,modifiedTime),nextPageToken"}
        if page_token:
            query["pageToken"] = page_token
        result = google_request(f"{DRIVE_API}/{encoded_id}/revisions?{urllib.parse.urlencode(query)}")
        for revision in result.get("revisions", []):
            modified = revision.get("modifiedTime", "")
            if revision.get("id") and (latest is None or modified >= latest[0]):
                latest = (modified, revision["id"])
        page_token = result.get("nextPageToken", "")
        if not page_token:
            break
    if latest is None:
        raise GoogleError("Google did not return a spreadsheet revision ID; refusing to write without a revision check.")
    return latest[1]


def rectangular_values(values: object, rows: int, columns: int) -> list[list[object]]:
    if not isinstance(values, list) or len(values) != rows:
        raise GoogleError(f"Values must contain exactly {rows} row(s) for the selected range.")
    if any(not isinstance(row, list) or len(row) != columns for row in values):
        raise GoogleError(f"Each values row must contain exactly {columns} cell(s) for the selected range.")
    if any(not isinstance(value, (str, int, float, bool)) for row in values for value in row):
        raise GoogleError("Sheet values must be strings, numbers, or booleans; use an empty string for a blank cell.")
    return values


def write_sheet(spreadsheet_id: str, sheet_name: str, cell_range: str, values: object) -> dict:
    rows, columns = sheet_range_size(cell_range)
    proposed = rectangular_values(values, rows, columns)
    encoded_id = urllib.parse.quote(spreadsheet_id, safe="")
    metadata_params = urllib.parse.urlencode({"fields": "id,name,mimeType,modifiedTime,webViewLink"})
    metadata = google_request(f"{DRIVE_API}/{encoded_id}?{metadata_params}")
    if metadata.get("mimeType") != "application/vnd.google-apps.spreadsheet":
        raise GoogleError("Writes are limited to native Google Sheets; the target file is not a native Sheet.")

    spreadsheet = google_request(f"{SHEETS_API}/{encoded_id}?fields=sheets(properties(sheetId,title))")
    selected_sheet = next((item.get("properties", {}) for item in spreadsheet.get("sheets", [])
                           if item.get("properties", {}).get("title") == sheet_name), None)
    if selected_sheet is None:
        available = [item.get("properties", {}).get("title", "") for item in spreadsheet.get("sheets", [])]
        raise GoogleError(f"Tab {sheet_name!r} not found; available tabs: {', '.join(available)}")

    revision_id = ""
    current: list[list[object]] = []
    for _attempt in range(3):
        before = latest_revision_id(spreadsheet_id)
        current = read_sheet(spreadsheet_id, sheet_name, cell_range, "UNFORMATTED_VALUE").get("values", [])
        after = latest_revision_id(spreadsheet_id)
        if before == after:
            revision_id = after
            break
    if not revision_id:
        raise GoogleError("The Sheet changed while the preview was being prepared; retry after edits settle.")
    current_rect = [[current[r][c] if r < len(current) and c < len(current[r]) else ""
                     for c in range(columns)] for r in range(rows)]
    escaped_name = sheet_name.replace("'", "''")
    target = f"'{escaped_name}'!{cell_range}"
    start_row, start_col, end_row, end_col = sheet_range_bounds(cell_range)
    print(f"Target: {metadata.get('name', spreadsheet_id)} · {metadata.get('webViewLink', '')}")
    print(f"Range: {target}\nCurrent values: {json.dumps(current_rect, ensure_ascii=False)}")
    print(f"Proposed values: {json.dumps(proposed, ensure_ascii=False)}")
    if current_rect == proposed:
        print("The selected cells already match; no Drive change was made.")
        return {"status": "already_current", "file": metadata.get("name"), "range": target}
    if input("Type YES to apply this Google Sheets change: ").strip() != "YES":
        print("Cancelled; no Drive change was made.")
        return {"status": "cancelled", "file": metadata.get("name"), "range": target}

    # Sheets has no revision precondition for batchUpdate. Recheck immediately
    # before writing and refuse if the preview is stale.
    latest = read_sheet(spreadsheet_id, sheet_name, cell_range, "UNFORMATTED_VALUE").get("values", [])
    latest_rect = [[latest[r][c] if r < len(latest) and c < len(latest[r]) else ""
                    for c in range(columns)] for r in range(rows)]
    if latest_rect != current_rect or latest_revision_id(spreadsheet_id) != revision_id:
        raise GoogleError("The Sheet changed after the preview; no write was made. Review it again.")

    cell_data = []
    for row in proposed:
        cells = []
        for value in row:
            if isinstance(value, bool):
                entered = {"boolValue": value}
            elif isinstance(value, (int, float)):
                entered = {"numberValue": value}
            else:
                entered = {"stringValue": value}
            cells.append({"userEnteredValue": entered})
        cell_data.append({"values": cells})
    payload = {
        "requests": [{"updateCells": {
            "range": {"sheetId": selected_sheet["sheetId"], "startRowIndex": start_row,
                      "endRowIndex": end_row, "startColumnIndex": start_col,
                      "endColumnIndex": end_col},
            "rows": cell_data,
            "fields": "userEnteredValue",
        }}],
    }
    write_error: GoogleError | None = None
    try:
        google_request(f"{SHEETS_API}/{encoded_id}:batchUpdate", method="POST", data=payload)
    except GoogleError as exc:
        write_error = exc
    readback = read_sheet(spreadsheet_id, sheet_name, cell_range, "UNFORMATTED_VALUE").get("values", [])
    readback_rect = [[readback[r][c] if r < len(readback) and c < len(readback[r]) else ""
                      for c in range(columns)] for r in range(rows)]
    if readback_rect != proposed:
        if write_error:
            raise GoogleError(f"The write response was uncertain ({write_error}); read-back does not match: {readback_rect!r}")
        raise GoogleError(f"Google accepted the write, but read-back did not match the approved values: {readback_rect!r}")
    return {"status": "written_and_verified" if not write_error else "readback_verified_after_uncertain_response",
            "file": metadata.get("name"),
            "webViewLink": metadata.get("webViewLink"), "range": target, "values": readback_rect}


def column_number(letters: str) -> int:
    result = 0
    for char in letters.upper():
        result = result * 26 + ord(char) - ord("A") + 1
    return result


def column_letters(number: int) -> str:
    letters = ""
    while number:
        number, remainder = divmod(number - 1, 26)
        letters = chr(ord("A") + remainder) + letters
    return letters


def read_xlsx_values(content: bytes, sheet_name: str, cell_range: str) -> list[list[object]]:
    """Read a bounded A1 range from an .xlsx file using only the standard library."""
    match = re.fullmatch(r"\$?([A-Z]{1,3})\$?(\d+)?(?::\$?([A-Z]{1,3})\$?(\d+)?)?", cell_range.upper())
    if not match:
        raise GoogleError(f"Invalid A1 range {cell_range!r} for an .xlsx workbook.")
    start_col = column_number(match.group(1))
    start_row = int(match.group(2) or 1)
    end_col = column_number(match.group(3) or match.group(1))
    end_row = int(match.group(4)) if match.group(4) else None
    if end_col < start_col or (end_row is not None and end_row < start_row):
        raise GoogleError(f"Invalid A1 range {cell_range!r}: its end is before its start.")

    main_ns = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    rel_ns = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    package_ns = "http://schemas.openxmlformats.org/package/2006/relationships"
    q = lambda namespace, tag: f"{{{namespace}}}{tag}"
    try:
        archive = zipfile.ZipFile(BytesIO(content))
        workbook = ElementTree.fromstring(archive.read("xl/workbook.xml"))
        relationships = ElementTree.fromstring(archive.read("xl/_rels/workbook.xml.rels"))
        targets = {item.attrib["Id"]: item.attrib["Target"]
                   for item in relationships.findall(q(package_ns, "Relationship"))}
        selected = next((item for item in workbook.findall(f".//{q(main_ns, 'sheet')}")
                         if item.attrib.get("name") == sheet_name), None)
        if selected is None:
            available = [item.attrib.get("name", "") for item in workbook.findall(f".//{q(main_ns, 'sheet')}")]
            raise GoogleError(f"Tab {sheet_name!r} not found in workbook; available tabs: {', '.join(available)}")
        relation_id = selected.attrib.get(q(rel_ns, "id"), "")
        target = targets.get(relation_id)
        if not target:
            raise GoogleError(f"Workbook tab {sheet_name!r} has no worksheet file.")
        sheet_path = target.lstrip("/") if target.startswith("/") else posixpath.normpath(posixpath.join("xl", target))
        worksheet = ElementTree.fromstring(archive.read(sheet_path))
        shared_strings: list[str] = []
        if "xl/sharedStrings.xml" in archive.namelist():
            shared_root = ElementTree.fromstring(archive.read("xl/sharedStrings.xml"))
            shared_strings = ["".join(node.text or "" for node in item.findall(f".//{q(main_ns, 't')}"))
                              for item in shared_root.findall(q(main_ns, "si"))]
    except (zipfile.BadZipFile, KeyError, ElementTree.ParseError) as exc:
        raise GoogleError("The .xlsx file could not be read as a valid workbook.") from exc

    cells: dict[int, dict[int, object]] = {}
    max_row = 0
    for row in worksheet.findall(f".//{q(main_ns, 'sheetData')}/{q(main_ns, 'row')}"):
        row_number = int(row.attrib.get("r", "0"))
        if row_number < start_row or (end_row is not None and row_number > end_row):
            continue
        max_row = max(max_row, row_number)
        for cell in row.findall(q(main_ns, "c")):
            reference = cell.attrib.get("r", "")
            cell_match = re.fullmatch(r"([A-Z]{1,3})(\d+)", reference.upper())
            if not cell_match:
                continue
            col_number = column_number(cell_match.group(1))
            if not start_col <= col_number <= end_col:
                continue
            cell_type = cell.attrib.get("t", "")
            value_node = cell.find(q(main_ns, "v"))
            if cell_type == "inlineStr":
                value: object = "".join(node.text or "" for node in cell.findall(f".//{q(main_ns, 't')}"))
            elif value_node is None or value_node.text is None:
                value = ""
            elif cell_type == "s":
                try:
                    value = shared_strings[int(value_node.text)]
                except (IndexError, ValueError):
                    value = value_node.text
            elif cell_type == "b":
                value = value_node.text == "1"
            else:
                value = value_node.text
            cells.setdefault(row_number, {})[col_number] = value
    if end_row is None:
        end_row = max_row
    return [[cells.get(row, {}).get(col, "")
             for col in range(start_col, end_col + 1)]
            for row in range(start_row, end_row + 1)]
