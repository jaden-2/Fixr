# Notification resolver progress

## Current design

Notification events are registered by event key through `NotificationEvents`. Each event declares its category, default channels, priority, and mandatory flag in the event enums. The channel declarations are the source of truth for whether an event may be resolved for a channel.

`ChannelResolver<T>` is the shared contract for channel resolvers. Each implementation identifies its channel and exposes a map from event key to `Function<Notification, T>`. The default `resolve` method looks up the event, checks that the event declares the resolver's channel, then invokes the mapped function. It fails explicitly when the channel is not enabled or when an eligible event has no registered function.

## Event mappings in place

| Channel | Mapped events |
| --- | --- |
| In-app | `auth.login`; all report activity events |
| Email | All auth events; report duplicate, processing failed, published, upvote, follow, comment, and unfollow |
| WhatsApp | None; no current event declares WhatsApp as a default channel |

The in-app and email maps use event enum keys rather than duplicating event key strings. This keeps the mapping visible while reducing drift when event keys change.

## Current limits

- The resolver functions are scaffolds. They currently return placeholder template identifiers and do not yet load source entity data, build the user-facing payload, render a template, or serialize a channel response.
- `NotificationResolverService` currently invokes only the in-app resolver. Its email and WhatsApp branches are empty.
- In-app publishing labels the SSE data as `application/json`; the current placeholder strings are not valid notification JSON payloads. Replace them with serialized output before treating the in-app path as complete.
- `NotificationPayload` currently defines `event`, `title`, `description`, and `link`, but the channel resolvers do not yet produce it.
- WhatsApp has no event-specific mappings until an event declares that channel.

## Next implementation steps

1. Decide the result type for each channel. In-app can return a `NotificationPayload`; email and WhatsApp can use channel-specific message/context types.
2. Implement each mapped function to load the required source entity data and produce that channel's result. Keep event-specific logic in its mapped function or a dedicated collaborator.
3. Wire the email and WhatsApp resolvers into `NotificationResolverService`, applying recipient preferences before dispatch.
4. Serialize the in-app payload as JSON and define delivery/status behavior for each channel.
5. Add or configure actual templates and provider-specific rendering once the event data models are established.
