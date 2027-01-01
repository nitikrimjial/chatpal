<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="name" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="type" description="text if left out" %>
<%@ attribute name="value" %>
<%@ attribute name="autocomplete" required="true" %>
<%@ attribute name="maxlength" %>
<%@ attribute name="hint" description="Shown under the field unless there is an error" %>
<%@ attribute name="error" %>
<%@ attribute name="wrong" type="java.lang.Boolean" description="Marks the field when the message is shown elsewhere" %>
<%@ attribute name="focus" type="java.lang.Boolean" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- A labelled field for the account pages. Passwords can be shown, and are never sent back to the page. --%>
<c:set var="bad" value="${not empty error or wrong}"/>
<div class="field">
    <label class="form-label" for="${name}"><c:out value="${label}"/></label>
    <div class="${type == 'password' ? 'password-field' : ''}">
        <input class="form-control ${bad ? 'is-invalid' : ''}" id="${name}" name="${name}" type="${empty type ? 'text' : type}"
               <c:if test="${type != 'password'}">value="<c:out value="${value}"/>"</c:if>
               autocomplete="${autocomplete}" <c:if test="${name != 'displayName'}">autocapitalize="none" spellcheck="false"</c:if>
               <c:if test="${not empty maxlength}">maxlength="${maxlength}"</c:if> required
               <c:if test="${bad}">aria-invalid="true"</c:if>
               <c:if test="${not empty hint or bad}">aria-describedby="${empty hint and empty error ? 'problem' : name.concat('-help')}"</c:if>
               <c:if test="${focus}">autofocus</c:if>>
        <c:if test="${type == 'password'}"><button type="button" class="show-password" aria-label="Show password" hidden>Show</button></c:if>
    </div>
    <c:if test="${not empty hint or not empty error}">
        <p id="${name}-help" class="field-help ${not empty error ? 'field-problem' : ''}"><c:out value="${not empty error ? error : hint}"/></p>
    </c:if>
</div>
