# Notification system progress

## Current design

Notification event enums define their category, key, channels, priority, and mandatory flag. `NotificationService` saves notifications with an optional JSON payload. `NotificationDispatchJob` polls due notifications in batches and passes each notification to `NotificationResolverService`.

Channel resolvers map event keys to event-specific payload or message builders. The shared `ChannelResolver<T>` checks that the event declares the resolver's channel before invoking the mapped handler.

## Channel status

| Channel | Current behavior |
| --- | --- |
| In-app | Resolves login and report activity events into JSON payloads and publishes them through SSE when the recipient is connected. |
| Email | Resolves account creation, login, OTP, and selected report activity events into HTML email templates. Provider dispatch is queued and paced at one message every 200 ms. |
| WhatsApp | No event currently declares WhatsApp as a default channel, so there are no event mappings. |

The frontend stream format, event list, links, notification preference endpoints, and current delivery limitations are documented in [In-app notifications for the frontend](in-app-notifications-frontend.md).

## Current limits

- SSE delivery is live-only, but missed in-app notifications can be recovered through the authenticated notification history endpoint.
- Email queueing is in-memory and rate-limited per application instance. Notification status changes to `Sent` when the email is queued for provider dispatch, not when Resend confirms delivery.
- Failed notification dispatches are marked `Failed`; automatic retry is not currently implemented.
- The in-app delete event uses a repository lookup that bypasses the report soft-delete restriction so it can resolve the title after deletion.
