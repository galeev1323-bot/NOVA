# NOVA 2.3.1 + website roadmap

Branch: `nova-2.3.1`

## Website MVP
- Responsive Russian landing page at `website/index.html`
- Product overview, feature cards, privacy section, AI section, GitHub build link
- No real account/login or download claims until configured and verified
- Deploy using GitHub Pages from the website folder or move to root when deployment is configured

## App feature roadmap
### Messaging
- Multi-pin message list, mark unread, expanded reactions
- Scheduled messages (requires persistent backend jobs/time handling)
- Chat folders and filters
- Saved Messages 2.0 with tags/search
- Media gallery tabs
- Polls and quiz polls
- Per-chat notification controls

### Profiles & stories
- Public user profile and NOVA ID
- Video avatar support only if performance and privacy constraints allow
- Story editor: text, drawing, sticker overlays, audience controls, viewing stats
- Profile gift display and gift history

### AI
- Chat translation and summary tools
- Local model catalog and on-device inference integration (engine/model compatibility and storage checks)
- Premium model catalogue as clearly marked entitlement, not simulated paywall

### Privacy & personalization
- Privacy visibility settings and blocking/reporting
- Chat themes, backgrounds, presets
- NOVA Vault: encrypted local storage design, security review before claiming protection

### Games
- Chess invitations and backend RPC/migration verification
- Small chat games, with opt-in sessions

## Backend and quality gates
- Verify Supabase migrations, RPCs, permissions/RLS, and schema cache
- Test transfer/gift logic server-side
- Do not expose service-role keys or secrets in app/site
- Validate each feature end-to-end before marking it complete
- Build and install APK after changes; separate demo UI from live functionality

## Release checklist
- Run Android build
- Verify migration application
- Smoke-test authentication, messaging, profiles, gifts, stories, AI, chess
- Review privacy and permissions
- Update changelog and limitations
