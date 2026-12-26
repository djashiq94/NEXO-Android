# NEXO Product, UI/UX and Platform Audit — Facebook + Messenger Benchmark

**Audit date:** 26 December 2026  
**Repository:** `djashiq94/NEXO-Android`  
**Database:** Supabase project `jkulhszqwgfuyqnqhnes`  
**Scope:** Read-only product/source/database audit plus development planning. No production feature schema was changed by this audit.

## 1. Executive result

NEXO already has a surprisingly broad social + messaging foundation. The Android source contains dedicated surfaces for Feed/Discover, Friends, Groups, Stories, Reels/short video, Profiles, Notifications, Channels, Messenger, calls, QR contacts, privacy/security and a shared design system. The database contains the corresponding social/messaging/security primitives, including posts, comments, reactions, stories, friendships/follows, conversations/messages, attachments, receipts, reactions, disappearing messages, profile privacy, notification queues, device/security records and platform-admin controls.

The main gap is **product completeness and UX coherence**, not the absence of a social foundation.

The development goal should therefore be:

> **Build a NEXO experience that matches the best interaction patterns of Facebook and Messenger, while keeping NEXO's own identity, privacy model and architecture.**

We should not copy Meta's proprietary assets, source code, trademarks, or pixel-for-pixel visual identity. We can reproduce the underlying interaction patterns users already understand—feed composition, story creation, reactions, comment threads, chat gestures, conversation organization, navigation hierarchy, media viewers, privacy controls, notifications and community management—and improve them with NEXO-specific privacy, reliability and accessibility.

## 2. Current NEXO platform audit

### Repository

The repository is a Kotlin Android application with Jetpack Compose UI and a large checked-in Supabase migration/test surface. The current tree includes dedicated implementations/tests for:

- Authentication and registration
- Home/feed and recommendations
- Discover/search
- Profiles and profile editing
- Friends/friend requests
- Groups
- Stories and Story creation/viewing
- Reels/short video and media editing
- Messenger/chat
- Channels
- Voice/video calls
- Notifications
- QR contacts
- Privacy and messaging privacy
- Security/session/device management
- Moderation/reporting
- Shared media, albums and attachments
- Shared design system and UI tests
- Automated Android and database validation workflows

The current shared design system already defines NEXO colors, spacing, radii, typography, light/dark themes, responsive widths, loading/error surfaces and accessibility semantics.

### Database

Current public database inventory:

- **65 public tables**
- **277 public functions**
- **47 public policies**
- **80 public triggers**
- **173 public indexes**
- **129 foreign keys**
- **3 sequences**

The current destination database is intentionally low-data/clean after the recent legacy-profile cleanup. The three service Auth accounts remain, while the three unwanted legacy Ashiqur profiles and their associated data were removed.

Important existing schema families include:

**Social**
- `profiles`
- `posts`
- `post_attachments`
- `post_comments`
- `post_comment_reactions`
- `post_comment_attachments`
- `post_reactions`
- `post_background_styles`
- `stories`
- `story_reactions`
- `story_replies`
- `story_views`
- `friendships`
- `friend_requests`
- `user_follows`
- `user_blocks`
- `user_restrictions`
- `profile_photo_albums`
- `profile_featured_items`
- `profile_pinned_posts`

**Messaging**
- `conversations`
- `conversation_members`
- `messages`
- `message_attachments`
- `message_reactions`
- `message_receipts`
- `message_deletions`
- `message_pins`
- `message_stars`
- `message_requests`
- `message_privacy_settings`
- `conversation_albums`
- `conversation_album_items`
- `conversation_notification_settings`
- `conversation_encryption_settings`
- `conversation_key_envelopes`

**Security / operations**
- `nexo_platform_admins`
- `nexo_moderation_audit_log`
- `nexo_security_events`
- `user_devices`
- `user_encryption_keys`
- `push_notification_queue`
- `notification_preferences`
- `nexo_diagnostic_audit`
- `nexo_system_announcements`
- `nexo_app_releases`

## 3. Facebook benchmark

Meta's current Facebook direction emphasizes a cleaner feed, prominent Reels/Friends/Marketplace/Profile navigation, immersive search, streamlined Story/post creation, better commenting, profile interest discovery and stronger local/exploration surfaces. Meta also describes Local/Explore, full-screen video, Groups, Events, Marketplace and Live as major discovery/community surfaces. citeturn947325search7turn947325search0

### NEXO already matches well

- Feed/posts
- Reactions
- Comments and replies
- Stories
- Reels/short video
- Friends/following
- Groups
- Profiles
- Notifications
- Search/Discover
- Privacy controls
- Moderation/reporting
- Media attachments
- Profile media/albums
- Feed personalization/favorites/snooze
- Responsive Compose UI

### High-priority Facebook gaps

1. **Marketplace**
   - Listing creation
   - Category/condition/price
   - Location
   - Seller profile
   - Buyer/seller messaging
   - Saved listings
   - Search/filter/sort
   - Report/block
   - Seller management

2. **Events**
   - Event creation
   - RSVP/Maybe/Decline
   - Date/time/location
   - Guest list
   - Event discussion
   - Reminders
   - Share/invite

3. **Live**
   - Live creation
   - Viewer count
   - Live comments/reactions
   - Moderator controls
   - Replay/archive
   - Notifications

4. **Pages / creator identity**
   - Public creator/business pages
   - Page roles
   - Page content
   - Page inbox
   - Page analytics
   - Verification/badges

5. **Advanced discovery**
   - Local
   - Explore
   - Topic/category hubs
   - Better full-screen search results
   - Interest-based recommendations

6. **Post composition depth**
   - Feelings/activities
   - People tagging
   - Hashtags
   - Check-ins
   - Scheduling
   - Rich link previews
   - Better audience composer
   - Draft management

7. **Profile depth**
   - Featured collections
   - Interests
   - Life-event style sections
   - Better mutual/common-interest discovery
   - Public creator/business modes

## 4. Messenger benchmark

Messenger's product direction emphasizes private, expressive and reliable communication. Meta has made end-to-end encryption the default for personal messages and provides secure-storage mechanisms for encrypted chat history across devices. citeturn947325search12

Meta also supports community-oriented conversation structures, including Messenger Communities with topic-based chats and moderation tools. citeturn947325search0turn947325search9

### NEXO already matches well

- One-to-one messaging
- Group conversations
- Message requests
- Text/media attachments
- Reactions
- Receipts/read state
- Typing indicators
- Pins/stars
- Message deletion
- Disappearing-message backend
- Privacy settings
- Conversation albums/shared media
- Calls
- Channels
- Community/group architecture
- Encryption-related schema
- Device/security/session management
- Push notification queue
- Moderation/reporting

### High-priority Messenger gaps

1. **Polished conversation list**
   - Unread grouping
   - Favorites
   - Pinned conversations
   - Archive
   - Spam/message-request separation
   - Search
   - Better online/active indicators

2. **Modern composer**
   - One-tap camera
   - Gallery
   - Voice recording
   - Document/file sharing
   - GIF/sticker architecture
   - Location sharing
   - Contact sharing
   - Polls
   - Reply/quote
   - Forward
   - Edit
   - Unsend/delete-for-everyone
   - Disappearing-message controls

3. **Conversation details**
   - Media/files/links tabs
   - Search in conversation
   - Nicknames
   - Themes
   - Notification controls
   - Member management
   - Admin/moderator roles
   - Shared album
   - Encryption/security status

4. **Calling UX**
   - Full-screen incoming call experience
   - Minimized call window
   - Speaker/Bluetooth routing
   - Camera flip
   - Mute/video controls
   - Group-call participant management
   - Reconnect/failure UX

5. **Community messaging**
   - Community container
   - Topic rooms
   - Announcement room
   - Moderator tools
   - Join/leave/invite
   - QR/share invite
   - Member roles

## 5. Facebook vs Messenger vs NEXO

| Product area | Facebook | Messenger | NEXO today | NEXO target |
|---|---|---|---|---|
| Feed | Excellent | Shared content | Strong | Excellent |
| Stories | Excellent | Story reactions/sharing | Strong | Excellent |
| Reels/video | Excellent | Shared media | Strong foundation | Excellent |
| Friends/following | Excellent | Contacts | Strong | Excellent |
| Groups/communities | Excellent | Communities | Strong groups/channels | Unified communities |
| 1:1 chat | Basic | Excellent | Strong | Excellent |
| Group chat | Basic | Excellent | Strong | Excellent |
| Calls | Live/video | Excellent | Present | Excellent |
| Marketplace | Excellent | Seller chat | Missing | Add |
| Events | Excellent | Event conversations | Missing | Add |
| Live | Excellent | Live interaction | Missing | Add |
| Pages/business | Excellent | Business inbox | Missing | Add |
| Search | Strong | Conversation search | Discover exists | Unified search |
| Notifications | Strong | Strong | Strong backend | Unified inbox |
| Privacy | Broad controls | E2EE/security | Strong security architecture | NEXO advantage |
| Moderation | Mature | Mature | Strong foundation | Admin-grade |
| Media editing | Mature | Mature | Good foundation | Better creator studio |
| Scheduled content | Mature | Limited | Missing | Add |
| Polls | Mature | Mature | Missing | Add |
| Location sharing | Mature | Mature | Missing | Add |
| Tags/mentions | Mature | Mentions | Partial notification foundation | Add full graph |
| Memories | Mature | Memories | Missing | Add |
| Creator analytics | Mature | Business tools | Missing | Add |
| Accessibility | Mature | Mature | Good semantics foundation | Systematic audit |
| Offline/resilience | Mature | Mature | Improving | Offline-first |
| Cross-device continuity | Mature | Mature | Architecture exists | Complete |

## 6. UI/UX direction

### Do not build a Facebook clone

NEXO should use **familiar interaction patterns, not a pixel-for-pixel clone**.

Target principles:

- Facebook-level information architecture
- Messenger-level chat ergonomics
- NEXO visual identity
- NEXO privacy/security defaults
- Fewer unnecessary screens
- Stronger empty/loading/error states
- Better accessibility
- Consistent bottom navigation
- Consistent top app bars
- Full-screen media viewers
- Gesture-friendly actions
- Contextual bottom sheets
- Progressive disclosure
- One-hand mobile operation
- Responsive tablet/foldable layouts
- Dark mode parity
- Motion that explains state changes rather than decorating them

### Proposed primary navigation

**Home**
- For You
- Friends
- Following
- Latest
- Stories
- Reels

**Communities**
- Groups
- Channels
- Communities
- Events

**Create**
- Post
- Story
- Reel
- Event
- Marketplace listing
- Live

**Messages**
- All
- Favorites
- Requests
- Groups
- Communities

**Profile**
- Timeline
- Photos
- Reels
- Friends
- Followers
- Saved
- Settings
- Privacy/Security

A unified **Search** entry should search people, posts, groups, messages, events, listings, hashtags and topics without forcing the user to understand which subsystem owns the content.

## 7. Missing database contracts to add

The next schema work should be deliberate and feature-driven.

### P0 — essential

- Post mentions/tags
- Hashtags
- Feelings/activities
- Check-ins/locations
- Polls/options/votes
- Scheduled posts
- Conversation polls
- Conversation locations
- Message edit/version history
- Forwarded-message metadata
- Conversation archives/favorites
- Unified search index/contracts

### P1 — major product surfaces

- Marketplace listings/items/categories/saved items
- Events/RSVPs/reminders
- Pages/creator/business accounts
- Live sessions/viewers/moderation
- Memories
- Creator insights
- Community/topic rooms

### P2 — differentiation

- AI-assisted composition/search/moderation
- Smart feed explanations
- Seller tools
- Creator studio
- Advanced recommendations
- Cross-device drafts
- Offline queue/sync

Every new table/function must include:
- RLS
- authorization contract
- privacy rules
- moderation/report path
- indexes
- deletion/retention behavior
- notification behavior where applicable
- Android repository/RPC contract
- integration tests
- migration replay evidence

## 8. Development roadmap

### Phase 0 — Audit and foundation
- Complete source/UI/database feature matrix
- Freeze the NEXO design tokens
- Define navigation architecture
- Resolve existing migration-provenance blockers
- Establish disposable full-stack acceptance environment
- Add UI regression snapshots/flows
- Audit accessibility

### Phase 1 — Facebook-quality core
- Redesign Home/feed navigation
- Upgrade composer
- Upgrade Stories
- Upgrade Reels
- Upgrade profile
- Unified search
- Advanced comments/replies
- Mentions/tags
- Hashtags
- Check-ins
- Better notifications

### Phase 2 — Messenger-quality core
- Conversation inbox redesign
- Modern composer
- Reply/edit/forward/unsend
- Voice messages
- Polls
- Location sharing
- Conversation search
- Media/files/links tabs
- Themes/nicknames
- Archive/favorites
- Improved calls
- Community chat model

### Phase 3 — Facebook missing surfaces
- Marketplace
- Events
- Live
- Pages/business profiles
- Creator tools
- Memories
- Local/Explore

### Phase 4 — NEXO advantage
- Stronger privacy defaults
- Transparent privacy/audience explanations
- Security center
- Device/session center
- E2EE status and recovery
- Offline-first messaging
- Better accessibility
- Low-bandwidth mode
- Data saver/media quality controls
- Export/delete controls

### Phase 5 — Quality gate
Every feature must pass:

1. Android UI test
2. Repository/unit test
3. PostgreSQL contract test
4. RLS/security test
5. Two-account authorization test
6. Notification test
7. Media lifecycle test where applicable
8. Offline/retry test where applicable
9. Accessibility test
10. Release APK size/signing/update test

## 9. Immediate development priority

The first implementation sprint should **not** start with Marketplace or Live.

Start with the surfaces users touch constantly:

1. **Global navigation redesign**
2. **Home/feed UX**
3. **Messenger inbox + chat UX**
4. **Post/Story/Reel composer**
5. **Profile UX**
6. **Search**
7. **Notifications**
8. **Comments/replies**
9. **Calls**
10. **Then Marketplace/Events/Live**

This gives NEXO a visibly better daily experience before adding large new backend domains.

## 10. Audit conclusion

NEXO is no longer a basic social-app prototype. It already has the architecture for a serious Facebook + Messenger-class product.

The biggest opportunity is to turn the existing breadth into a **single coherent product experience**:

**Facebook-grade discovery + Messenger-grade communication + NEXO-grade privacy/security.**

The development plan should prioritize UX consistency and core interaction quality first, then add the missing commercial/community surfaces, and finally use NEXO's privacy, security, low-bandwidth and reliability capabilities as differentiation.

**Audit status:** COMPLETE for source/schema planning.  
**Implementation status:** PLANNED — no feature implementation was performed by this audit.  
**Production safety:** No live social feature schema or user data was changed by this audit.
