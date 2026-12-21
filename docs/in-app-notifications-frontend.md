# In-app notifications for the frontend

This document describes the current in-app notification stream exposed by Fixr. The stream uses Server-Sent Events (SSE); notification creation and payload resolution happen on the backend.

## Connect to the stream

Open an authenticated SSE connection to:

```text
GET /api/v1/fixr/user/notifications/subscribe
Accept: text/event-stream
```

The controller authenticates the request and subscribes the current user's username to an SSE emitter. When a notification is dispatched while that connection is active, the server sends an event with:

- `id`: the notification ID
- `event`: the notification event key, such as `Activity.report_published`
- `data`: a JSON object described below

Example wire event:

```text
id: 5b19ad1e-9c3e-49fb-bf92-439a8c51b844
event: Activity.report_published
data: {"event":"Activity.report_published","title":"Report published","description":"Your report is now live on Fixr. (‘Pothole on Oak Street’).","link":"https://app.fixr.ng/reports/5ec7405f-140a-4930-ae7d-6c357889f7c4"}
```

In browser code, parse `MessageEvent.data` as JSON. The SSE event name and the JSON `event` field carry the same key. The SSE event ID is the notification ID and is not part of the JSON object.

## JSON payload

Every currently resolved in-app event has this shape:

```json
{
  "event": "Activity.report_published",
  "title": "Report published",
  "description": "Your report is now live on Fixr. (‘Pothole on Oak Street’).",
  "link": "https://app.fixr.ng/reports/5ec7405f-140a-4930-ae7d-6c357889f7c4"
}
```

| Field | Type | Meaning |
| --- | --- | --- |
| `event` | string | Stable backend event key. Use this to select event-specific UI or analytics behavior. |
| `title` | string | Short user-facing heading. |
| `description` | string | User-facing notification text. |
| `link` | string | Absolute frontend URL for the relevant screen. |

All four fields are currently populated. Render `title` and `description` as text. Treat `link` as a navigation target; the report routes use the configured frontend base URL and report path.

## Current event keys and content

| Event key | Title | Description pattern | Link target |
| --- | --- | --- | --- |
| `Security.login` | New login | A new login was detected on your Fixr account. | Frontend base URL |
| `Activity.report_submitted` | Report submitted | Your report has been submitted. Includes the report title. | Report page |
| `Activity.report_processing` | Report processing | We have started processing your report. Includes the report title. | Report page |
| `Activity.duplicate_report` | Similar report found | The report title matches an existing report; Fixr will connect it with the existing discussion. | Report page for the submitted report |
| `Activity.report_processing_failed` | Report processing failed | We could not process the report; please try again. Includes the report title. | Report page |
| `Activity.report_deleted` | Report deleted | Your report is no longer available. Includes the report title. | Report page |
| `Activity.report_published` | Report published | Your report is now live on Fixr. Includes the report title. | Report page |
| `Activity.report_upvote` | Your report received support | Someone upvoted the report. Includes the report title. | Report page |
| `Activity.report_follow` | Someone followed your report | Someone is now following the report. Includes the report title. | Report page |
| `Activity.report_comment` | New comment on your report | The commenter username commented on the report. | Report page |
| `Activity.report_unfollow` | Report unfollowed | You have unfollowed this report. Includes the report title. | Report page |

The event key is formed from the event category and event name. `Security.login` is the only current authentication event sent in-app. Account creation and OTP events are email-only.

## How notifications reach the browser

1. A backend action creates a scheduled notification with its recipient, event key, and source entity.
2. The notification dispatcher polls due notifications every second, in batches of up to 100.
3. The resolver checks that the event includes the in-app channel and applies the recipient's in-app subscription and priority preferences.
4. The in-app resolver loads any needed report, vote, or comment data and serializes the payload.
5. If the recipient currently has an SSE connection, the payload is sent on that connection.

The frontend should keep the connection open and reconnect when it closes. Notifications are not replayed on reconnect; use notification history below to recover missed items.

## Notification history

Fetch persisted in-app notifications newest first:

```http
GET /api/v1/fixr/user/notifications?pageNum=0&pageSize=30
```

Authentication is required. `pageNum` is zero-based and nonnegative. `pageSize` defaults to 30 and must be between 1 and 100. The response is a Spring `PagedModel` whose `content` items have this shape:

```json
{
  "notificationId": "5b19ad1e-9c3e-49fb-bf92-439a8c51b844",
  "status": "Sent",
  "payload": {
    "event": "Activity.report_published",
    "title": "Report published",
    "description": "Your report is now live on Fixr. (‘Pothole on Oak Street’).",
    "link": "https://app.fixr.ng/reports/5ec7405f-140a-4930-ae7d-6c357889f7c4"
  },
  "createdAt": "2026-12-21T10:15:30+01:00",
  "sentAt": "2026-12-21T10:16:30+01:00"
}
```

Only in-app event keys are returned. Notifications still in `Scheduled` status are omitted. A `Failed` status can mean another channel failed after the in-app payload was resolved.

Mark an owned in-app notification as read:

```http
PATCH /api/v1/fixr/user/notifications/5b19ad1e-9c3e-49fb-bf92-439a8c51b844/read
```

Authentication is required; success returns `204 No Content`. The ID must belong to the authenticated user and refer to an in-app event.

## Notification preferences

Both preference endpoints require an authenticated user. Preferences are separate for in-app, email, and WhatsApp channels.

Read all preferences:

```http
GET /api/v1/fixr/user/notifications/preferences
```

Example response:

```json
{
  "inApp": { "subscribed": true, "priority": "Medium" },
  "email": { "subscribed": true, "priority": "Medium" },
  "whatsapp": { "subscribed": false, "priority": "Medium" }
}
```

Replace one channel's preference:

```http
PATCH /api/v1/fixr/user/notifications/preferences/in-app
Content-Type: application/json

{
  "subscribed": true,
  "priority": "Low"
}
```

The channel path accepts `in-app`, `email`, or `whatsapp`. Both request fields are required. `priority` must be `Low`, `Medium`, or `High`. The response is the updated preference object for that channel.

`subscribed: false` disables that channel. When subscribed, the channel's priority acts as a minimum threshold: events at that priority or higher can be delivered. `Low` allows all priorities; `High` allows only high-priority events. WhatsApp starts unsubscribed for new accounts.

## Current implementation notes

- SSE delivery is live-only, but missed notifications can be recovered from history through `GET /api/v1/fixr/user/notifications`.
- A report deep link is built from `fixr.client.baseUrl` and `fixr.client.view-existing-report-path`. If the configured path contains `{reportId}`, it is replaced; otherwise the report ID is appended.
- The delete event uses an unfiltered repository lookup so it can still resolve the report title after the report is soft-deleted.
- Payload wording is generated by the backend and can change. The event keys are the better choice for stable client-side branching.
