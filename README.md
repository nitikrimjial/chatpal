# ChatPal

A chat application for private and group conversations, built with Java and Spring Boot.

**Live site:** https://chatpal-h8ls.onrender.com

The free server sleeps after 15 minutes without visitors. The first visit after that takes about a minute to load.

You can register with your email or Google account, chat privately or in groups, and see messages, typing, read ticks and online status live.

- **Profiles:** a photo, an "about me" and links. Contacts can have names that only you see.
- **Messages:** edit your own for 15 minutes, and delete them for yourself or for everyone.
- **Chats:** archive, delete or export them as a text file.
- **Themes:** light, dark and six colours for the whole app, and a theme of its own for any chat. Only you see them.
- **Safety:** block and report people.

## Technology

| Area | Used |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring MVC |
| Live messaging | Spring WebSocket with STOMP |
| Security | Spring Security, JWT in an HttpOnly cookie, BCrypt, Google login (OpenID Connect) |
| Data | Hibernate (Spring Data JPA), Flyway, MySQL |
| Pages | JSP, Bootstrap 5.3, plain JavaScript modules |
| Email | Brevo, through its web API |
| Hosting | Docker on Render, TiDB Cloud (MySQL-compatible) |

## How accounts work

- An account is created only after the code sent to its email has been entered. Unfinished sign-ups expire after an hour.
- People log in with their username or email. A forgotten password is replaced with the help of an emailed code, which also logs out every device.
- Codes have 6 digits, last 10 minutes, allow 5 tries and only work in the browser that asked for them. The database holds a keyed hash of the code, never the code.
- Nobody gets more than 5 emails an hour, and nobody can request more than 20.
- People can also continue with Google, and choose a username the first time. Google's answer is accepted only if it is signed by Google, recent, and meant for the login that this browser started. ChatPal reads the name and email from it and keeps no access to the Google account.
- A Google login joins an existing account with the same email only if Google runs that mailbox: a Gmail address or a company address at Google. Otherwise the person logs in with their password.
- Accounts made with Google have no password until their owner sets one through "Forgot password".
- No page reveals whether an email has an account. Its owner is told by email instead.
- New passwords need 10 characters, may not contain the account's own details and are checked against known data leaks. Only the first 5 characters of the password's SHA-1 hash are sent to [Pwned Passwords](https://haveibeenpwned.com/Passwords) for that.
- Accounts from before emails were asked for are invited to add one when they log in.
- Logging in sets a signed token that lasts 12 hours. It is kept in a cookie that page scripts cannot read, so the server stores no sessions. Each account has a login version, and raising it ends all earlier tokens.
- Passwords are stored as BCrypt hashes. An unknown account takes as long to reject as a wrong password.
- Five wrong passwords block that account for 15 minutes for the address they came from. Twenty block the address itself.
- Logging out also ends the live connections that were opened with that login, and so does the end of the 12 hours.
- Every form carries a CSRF token, and a content security policy allows only ChatPal's own files to load.

The page at `/privacy` tells people what ChatPal keeps about them. It has to change together with what ChatPal stores, logs or sends to other services.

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
| `PUT`, `DELETE /api/conversations/{id}/archive` | Archives a conversation in your own list, or takes it out again |
| `PUT /api/conversations/{id}/theme` | Gives a conversation its own colours on your side. `null` makes it look like the rest of the app again |
| `DELETE /api/conversations/{id}/history` | Deletes a private chat on your side |
| `GET /api/conversations/{id}/messages` | Reads messages, 30 at a time by default. `limit` allows up to 100, `beforeSeq` loads older ones, `afterSeq` newer ones |
| `PATCH /api/messages/{id}` | Edits your own message, up to 15 minutes after sending it |
| `DELETE /api/messages/{id}?for=me` | Hides a message on your side |
| `DELETE /api/messages/{id}?for=everyone` | Removes the text of your own message |

- Someone outside a conversation gets the same "not found" answer as for one that does not exist.
- Only a group's admin can rename it or change its members. If the admin leaves, the person who has been in the group longest takes over.
- A unique key for each pair of people means two of them can never end up with two private chats, even if both start one at the same moment.
- Changes to a group lock its row, so they happen one after another. Sending, editing and deleting messages use the same lock.
- A deleted message keeps its row and number, without its text. Once both people have deleted a private chat, its messages are removed from the database.

## People API

| Request | Does |
|---|---|
| `GET /api/users/{id}/profile` | Shows someone's profile |
| `GET /api/users/{id}/photo` | Loads someone's photo |
| `PUT /api/me/profile` | Changes your own name, about me and links |
| `PUT /api/me/appearance` | Chooses the `brightness` and `theme` of the whole app, for yourself only |
| `PUT`, `DELETE /api/me/photo` | Changes or removes your own photo |
| `/api/contacts` | Lists and changes your contacts and your names for them |
| `/api/blocks` | Lists, blocks and unblocks people |
| `POST /api/users/{id}/report` | Emails a report to the address in `MAIL_FROM` |

- Every photo is decoded and saved again as a small JPEG, which drops hidden details such as the place it was taken.
- A block stops private messages both ways, and hides photo, profile and online status from each other. Nobody is told about it.

## Live messaging

A page connects to `/ws` with its login cookie, using STOMP over WebSocket, and receives everything on `/user/queue/events`.

| Page sends | Body | Members receive |
|---|---|---|
| `/app/ready` | | Only the page that asked: `READY`, once its events arrive |
| `/app/message.send` | `conversationId`, `content`, `clientId` | `MESSAGE` with the saved message |
| `/app/typing` | `conversationId` | `TYPING`, except for the person typing |
| `/app/read` | `conversationId`, `seq` | `READ` with how far that person has read |

The server also sends `PRESENCE` when someone goes online or offline, `CONVERSATION` when a group is created or changed or you archive a chat or choose its theme, `CONVERSATION_REMOVED` when you are no longer in a group or deleted a chat, `MESSAGE_CHANGED` when a message was edited or deleted, `PROFILE` when someone changes their name or photo, `PEOPLE` to your own pages when your contacts or blocks change, `APPEARANCE` to your own pages when you choose another look, and `ERROR` when something was refused.

- Events are sent only after the change is saved, so nobody sees a message that was lost.
- The `clientId` comes back with the message, so the sender's page can match it to the one it already shows.
- Read positions only move forward, even when several pages report at once.
- Someone is online while they have a page open. Going offline waits 5 seconds, so reloading a page does not show.
- Pages can only listen to their own events, and only ChatPal's own pages can connect.
- One person can have 20 connections open. A connection that keeps sending more than 20 requests a second is closed.
- Who is online is kept in memory, so the application runs as a single instance.

## The chat page

`chat.jsp` holds the layout and `static/js/chat` the scripts. There is no build step.

| Script | Does |
|---|---|
| `main.js` | Draws the page and reacts to clicks, scrolling and live events |
| `state.js` | Knows the conversations, messages, read positions and who is typing |
| `rows.js`, `format.js` | Group messages, and write dates and names |
| `live.js`, `api.js` | Talk to the server |
| `panels.js`, `people-search.js` | Start chats and manage groups |
| `people.js`, `profiles.js` | Know your contacts and blocks, and show profiles |
| `photo-editor.js`, `crop.js` | Move and zoom a profile photo before it is uploaded |
| `tools.js`, `menu.js`, `export.js` | Edit, delete, archive and export through small menus |
| `appearance.js`, `choice.js` | Show a theme at once and save it in the background. The colours are in `css/themes.css` |
| `dialogs.js` | Opens panels and asks before something is deleted |
| `dom.js` | Builds page elements, always adding text as text and never as HTML |

- After a lost connection the page reconnects by itself and loads what it missed, including edits and deleted messages.
- An exported chat is put together in the browser. The server keeps no copy.
- Messages are numbered, so the page notices a missing one and fetches it instead of showing a gap.
- A message counts as read once the end of the conversation has been on the screen of a visible page.
- A message the server did not confirm is marked, and the writer decides whether to send it again. The page never resends on its own, because the first try may have arrived.

## Database

| Table | Holds |
|---|---|
| `users`, `profile_links` | Accounts and their profiles |
| `email_codes` | Emailed codes that are waiting to be entered, with the details of accounts to be created |
| `conversations` | Private chats and groups, with the number of the newest message |
| `conversation_members` | Who is in each conversation and how far they have read |
| `messages` | Message text, sender and time |
| `hidden_messages` | Messages someone deleted only for themselves |
| `profile_photos` | Small profile photos |
| `contacts`, `blocks` | Who saved or blocked whom |

Messages are numbered 1, 2, 3 and so on within each conversation. The number is assigned while the conversation row is locked, which keeps messages in order and makes the unread count a subtraction. Flyway creates the tables when the application starts.

## Run it locally

You need Java 21 and MySQL 9.7, with MySQL running. The commands are for PowerShell on Windows.

1. Get the code. Run everything below from the project folder, because ChatPal reads its settings from there.

   ```powershell
   git clone https://github.com/nitikrimjial/chatpal.git
   cd chatpal
   ```

2. Copy `.env.example` to `.env`. Set `DB_PASSWORD` to at least 16 letters and digits, and `JWT_SECRET` to at least 32 random characters.
3. Create the databases. The script asks for your MySQL root password.

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\create-databases.ps1
   ```

4. Build ChatPal, which also runs the server tests. Then start it and open http://localhost:8080.

   ```powershell
   .\mvnw.cmd package
   java -jar target\chatpal.war
   ```

Without an email service, ChatPal writes its emails to the log, so you find the codes in the terminal. To send real emails, set `BREVO_API_KEY` and `MAIL_FROM` in `.env`.

For Google login, create an OAuth client of the type "Web application" in the [Google Cloud console](https://console.cloud.google.com/auth/clients), with the redirect address `http://localhost:8080/login/oauth2/code/google`. Put its id and secret in `.env` as `CHATPAL_GOOGLE_CLIENT_ID` and `CHATPAL_GOOGLE_CLIENT_SECRET`. Without them, the button is not shown.

On macOS or Linux, use `./mvnw` instead of `.\mvnw.cmd`. The script in step 3 only runs on Windows, so create the databases `chatpal` and `chatpal_test` yourself, along with a MySQL user that has all rights on both.

To chat with yourself, log in as the second person in a private window. Two tabs of the same window share one login.

## Tests

```powershell
.\mvnw.cmd verify
```

The page scripts have their own tests, which need Node.js 22 or newer:

```powershell
node --test "src/test/js/*.test.js"
```

The server tests use a real database, `chatpal_test`, and never touch the development one. Each push to `main` and each pull request runs the server tests on both MySQL and TiDB, runs the page tests and builds the Docker image.

## Deployment

`render.yaml` describes the service. Render builds the `Dockerfile` and deploys once the checks pass. The `chatpal` database has to exist before the first start. These values are set on Render, never in the repository:

| Variable | Value |
|---|---|
| `DB_URL` | `jdbc:mysql://<host>:4000/chatpal` |
| `DB_USERNAME`, `DB_PASSWORD` | The database login |
| `BREVO_API_KEY` | An API key from Brevo |
| `MAIL_FROM` | The sender address confirmed in Brevo. The privacy page shows it as the address to write to |
| `CHATPAL_GOOGLE_CLIENT_ID`, `CHATPAL_GOOGLE_CLIENT_SECRET` | The Google client, whose redirect address is `https://<site>/login/oauth2/code/google`. Optional |
| `JWT_SECRET` | Generated by Render |

The `prod` profile requires a verified, encrypted database connection and an email service, and sends cookies only over HTTPS.

## Fonts and icons

Baloo 2 and Mukta are used under the SIL Open Font License. The license texts are in `src/main/resources/static/fonts`. The icons come from Bootstrap Icons, under the MIT License.
