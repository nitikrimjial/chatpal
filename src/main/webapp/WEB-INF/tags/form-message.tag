<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="error" %>
<%@ attribute name="note" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- One line above a form: a problem with the whole form, or news. --%>
<c:choose>
    <c:when test="${not empty error}"><p class="form-problem" id="problem" role="alert"><c:out value="${error}"/></p></c:when>
    <c:when test="${not empty note}"><p class="form-note" role="status"><c:out value="${note}"/></p></c:when>
</c:choose>
