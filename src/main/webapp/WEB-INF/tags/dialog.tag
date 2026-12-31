<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="id" required="true" %>
<%@ attribute name="title" required="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<dialog id="${id}" class="panel" aria-labelledby="${id}-title">
    <header class="panel-header">
        <h2 id="${id}-title"><c:out value="${title}"/></h2>
        <form method="dialog"><button class="icon-button" aria-label="Close"><svg class="icon" aria-hidden="true"><use href="#icon-close"></use></svg></button></form>
    </header>
    <jsp:doBody/>
</dialog>
