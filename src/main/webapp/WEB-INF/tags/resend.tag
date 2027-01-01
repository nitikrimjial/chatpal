<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="action" required="true" %>
<%@ attribute name="wait" required="true" description="Seconds until another code may be sent" %>
<%@ attribute name="startAgain" required="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="resend">
    <p>No email after a minute? Look in your spam folder.</p>
    <form method="post" action="${action}">
        <input type="hidden" name="_csrf" value="${_csrf.token}">
        <button class="text-button" id="resend" data-wait="${wait}">Send a new code</button>
    </form>
    <a href="${startAgain}">Use another address</a>
</div>
