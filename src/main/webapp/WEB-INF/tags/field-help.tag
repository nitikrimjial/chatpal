<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="id" required="true" %>
<%@ attribute name="error" %>
<%@ attribute name="hint" required="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- The line under a field: what went wrong if there is a problem, otherwise a hint. --%>
<p id="${id}" class="field-help ${not empty error ? 'field-problem' : ''}"><c:out value="${not empty error ? error : hint}"/></p>
