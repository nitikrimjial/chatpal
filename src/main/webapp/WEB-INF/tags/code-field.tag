<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="value" %>
<%@ attribute name="wrong" type="java.lang.Boolean" %>
<%@ attribute name="focus" type="java.lang.Boolean" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- The box for an emailed code. Phones offer a number pad. --%>
<div class="field">
    <label class="form-label" for="code">6-digit code</label>
    <input class="form-control code-input ${wrong ? 'is-invalid' : ''}" id="code" name="code" value="<c:out value="${value}"/>"
           inputmode="numeric" autocomplete="one-time-code" maxlength="12" required
           <c:if test="${wrong}">aria-invalid="true" aria-describedby="problem"</c:if>
           <c:if test="${focus}">autofocus</c:if>>
</div>
