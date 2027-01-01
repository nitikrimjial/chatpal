<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<%-- Keep this true: change it together with what ChatPal stores, logs or sends to others, and update the date. --%>
<t:page title="Privacy">
    <header class="app-bar"><div class="container"><a class="brand" href="/">ChatPal</a></div></header>
    <main class="container long-text">
        <h1>Privacy</h1>
        <p>This page says what ChatPal keeps about you, and why. ChatPal has no ads, doesn't track you on other sites and doesn't sell your data.</p>

        <h2>What ChatPal keeps</h2>
        <ul>
            <li><strong>Your name, username and email.</strong> The email is for logging in, for the codes ChatPal sends you and for news about your password.</li>
            <li><strong>Your password</strong>, scrambled in a way that can't be reversed. Nobody can look it up.</li>
            <li><strong>Your chats:</strong> who is in them, the messages, when they were sent and how far you have read.</li>
            <li><strong>When you were last online.</strong></li>
        </ul>
        <p>If you start signing up but never enter the code, the sign-up stops working after an hour. Its details are removed the next time anyone asks ChatPal for a code.</p>

        <h2>If you continue with Google</h2>
        <p>Google tells ChatPal your name, your email, a number that stands for your Google account, and a link to your profile picture. ChatPal uses the name and email to set up your account, and keeps the number to recognise you next time. It doesn't use the picture. It uses these details only to create your account and log you in, and can't open anything else in your Google account.</p>

        <h2>Who can see what</h2>
        <ul>
            <li>Anyone with a ChatPal account can find you by your username, and sees your name.</li>
            <li>People you share a chat with also see when you are or were online and how far you have read. Someone who joins a group can read its earlier messages.</li>
            <li>Other people on ChatPal never see your email.</li>
            <li>Messages are encrypted on their way to and from ChatPal, but not end to end. The person who runs this site could read them in the database, so don't send passwords or bank details in a chat.</li>
        </ul>

        <h2>Services ChatPal relies on</h2>
        <ul>
            <li><strong>Render</strong> runs the site, in Singapore. It handles the technical details of every visit, such as your internet address.</li>
            <li><strong>TiDB Cloud</strong> holds the database.</li>
            <li><strong>Brevo</strong> delivers ChatPal's emails, so it receives your email address and what the email says.</li>
            <li><strong>Google</strong> confirms who you are, only if you continue with Google.</li>
            <li><strong>Pwned Passwords</strong> checks whether a new password has leaked somewhere. It receives five characters of a scrambled version, never the password or who you are.</li>
        </ul>

        <h2>Internet addresses</h2>
        <p>ChatPal counts wrong passwords and requested codes for each internet address, to stop people who are guessing. The counts aren't saved in the database. An address that gets blocked is written to the server's log.</p>

        <h2>Cookies</h2>
        <p>ChatPal only uses cookies it needs: to keep you logged in for up to 12 hours, to protect its forms, and to remember a sign-up or code you are in the middle of. Your browser also notes which account is open, so that your other tabs notice when you switch.</p>

        <h2>See, correct or delete your data</h2>
        <p>ChatPal keeps your account and messages until you ask for them to be deleted. To do that, or to get a copy or correct something, write to
            <c:choose>
                <c:when test="${not empty contact}"><a href="mailto:<c:out value="${contact}"/>"><c:out value="${contact}"/></a></c:when>
                <c:otherwise>the person who runs this site</c:otherwise>
            </c:choose> from the email address of your account.</p>

        <p class="updated">Last changed on 1 January 2027</p>
    </main>
</t:page>
