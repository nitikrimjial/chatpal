# ChatPal

A chat application for private and group conversations, built with Java and Spring Boot.

**Live site:** https://chatpal-h8ls.onrender.com

The free server sleeps after 15 minutes without visitors. The first visit after that takes about a minute to load.

**Status:** accounts, conversations and live messaging are finished on the server. The chat screen is in progress.

## Technology

| Area | Used |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring MVC |
| Live messaging | Spring WebSocket with STOMP |
| Security | Spring Security, JWT in an HttpOnly cookie, BCrypt |
| Data | Hibernate (Spring Data JPA), Flyway, MySQL |
| Pages | JSP, Bootstrap 5.3 |
| Hosting | Docker on Render, TiDB Cloud (MySQL-compatible) |

## How accounts work

- Logging in sets a signed token that lasts 12 hours. It is kept in a cookie that page scripts cannot read, so the server stores no sessions.
- Passwords are stored as BCrypt hashes. An unknown username takes as long to reject as a wrong password.
- Five wrong passwords block that username for 15 minutes from the address they came from.
- Every form carries a CSRF token, and a content security policy allows only ChatPal's own files to load.

## Conversations API

All addresses need a logged-in user and return JSON. Requests that change something also need the CSRF token in an `X-XSRF-TOKEN` header.

| Request | Does |
|---|---|
| `GET /api/users?q=` | Finds people by the start of their username |
| `GET /api/conversations` | Lists your conversations with the last message and unread count |
| `POST /api/conversations/private` | Opens the chat with one person, creating it the first time |
| `POST /api/conversations/group` | Creates a group of up to 50 people |
| `PATCH /api/conversations/{id}` | Renames a group |
| `POST /api/conversations/{id}/members` | Adds people to a group |
| `DELETE /api/conversations/{id}/members/{userId}` | Removes someone, or leaves the group |
| `GET /api/conversations/{id}/messages` | Reads messages, 30 at a time by default. `beforeSeq` loads older ones, `afterSeq` newer ones |

- Someone outside a conversation gets the same "not found" answer as for one that does not exist.
- Only a group's admin can rename it or change its members. If the admin leaves, the person who has been in the group longest takes over.
- A unique key for each pair of people means two of them can never end up with two private chats, even if both start one at the same moment.
- Changes to a group lock its row, so they happen one after another.

## Live messaging

A page connects to `/ws` with its login cookie, using STOMP over WebSocket, and receives everything on `/user/queue/events`.

| Page sends | Body | Members receive |
|---|---|---|
| `/app/message.send` | `conversationId`, `content`, `clientId` | `MESSAGE` with the saved message |
| `/app/typing` | `conversationId` | `TYPING`, except for the person typing |
| `/app/read` | `conversationId`, `seq` | `READ` with how far that person has read |

The server also sends `PRESENCE` when someone goes online or offline, `CONVERSATION` when a group is created or changed, `CONVERSATION_REMOVED` to someone who is no longer in a group, and `ERROR` when something was refused.

- Events are sent only after the change is saved, so nobody sees a message that was lost.
- The `clientId` comes back with the message, so the sender's page can match it to the one it already shows.
- Read positions only move forward, even when several pages report at once.
- Someone is online while they have a page open. Going offline waits 5 seconds, so reloading a page does not show.
- Pages can only listen to their own events, and only ChatPal's own pages can connect.
- Who is online is kept in memory, so the application runs as a single instance.

## Database

| Table | Holds |
|---|---|
| `users` | Accounts |
| `conversations` | Private chats and groups, with the number of the newest message |
| `conversation_members` | Who is in each conversation and how far they have read |
| `messages` | Message text, sender and time |

Messages are numbered 1, 2, 3 and so on within each conversation. The number is assigned while the conversation row is locked, which keeps messages in order and makes the unread count a subtraction. Flyway creates the tables when the application starts.

## Run it locally

You need Java 21 and MySQL 9.7.

1. Copy `.env.example` to `.env`. Set `DB_PASSWORD` to at least 16 letters and digits, and `JWT_SECRET` to at least 32 random characters.
2. Create the databases. The script asks for your MySQL root password.

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\create-databases.ps1
   ```

3. Start ChatPal and open http://localhost:8080.

   ```powershell
   .\mvnw.cmd package
   java -jar target\chatpal.war
   ```

## Tests

```powershell
.\mvnw.cmd verify
```

The tests use a real database, `chatpal_test`, and never touch the development one. Each push to `main` runs them on both MySQL and TiDB and builds the Docker image.

## Deployment

`render.yaml` describes the service. Render builds the `Dockerfile` and deploys once the checks pass. These values are set on Render, never in the repository:

| Variable | Value |
|---|---|
| `DB_URL` | `jdbc:mysql://<host>:4000/chatpal` |
| `DB_USERNAME`, `DB_PASSWORD` | The database login |
| `JWT_SECRET` | Generated by Render |

The `prod` profile requires a verified, encrypted database connection and sends cookies only over HTTPS.

## Fonts

Baloo 2 and Mukta are used under the SIL Open Font License. The license texts are in `src/main/resources/static/fonts`.
