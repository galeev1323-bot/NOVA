# NOVA Web — motion update (2027-01-02)

## Scope
Improve the existing NOVA Web chat interactions without changing authentication, Supabase queries, database schema, or message delivery.

## Repository finding
The current `docs/index.html` contains the working NOVA Web MVP as plain HTML/CSS/JavaScript. There is no React, TypeScript, Vite, Framer Motion, or package.json in the repository. To avoid introducing a second, disconnected client or migrating the existing messenger unsafely, this change uses native CSS/DOM animation in the current client. No dependency was added.

## Changes
- New messages animate in using opacity and transform only (200 ms).
- Chat content gets a short entrance transition when a conversation opens (220 ms).
- Realtime message insertion follows the bottom only when the reader was already within 96 px of it; readers browsing older messages keep their scroll position.
- Initial chat loading still jumps directly to the latest message.
- Existing `prefers-reduced-motion` rules disable the added motion.
- Scroll animations use the browser's native smooth scrolling; no forced synchronous layout read was introduced.

## Limitations
- The current web client has no remote typing-presence protocol or reaction data/UI, so typing indicators and reaction animations cannot be connected honestly in this change.
- The current UI has no React modal/navigation component architecture; no Framer Motion dependency was added.
- This is a source change only. No browser/device FPS measurement or production deployment was performed.

## Validation
- Source anchors were checked before replacement; one targeted CSS block and two targeted JavaScript blocks were updated.
- A build/test was not run: this repository has no Vite/package setup for NOVA Web.
- Branch: `feature/nova-web-motion`.
