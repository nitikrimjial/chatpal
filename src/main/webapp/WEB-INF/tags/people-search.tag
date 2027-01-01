<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="id" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- A field that finds contacts by any of their names, and other people by username. js/chat/people-search.js fills in the results. --%>
<div class="people-search" id="${id}">
    <label class="form-label" for="${id}-field"><c:out value="${label}"/></label>
    <input class="form-control" id="${id}-field" type="search" autocomplete="off" autocapitalize="none" spellcheck="false"
           maxlength="60" placeholder="Contact or username" aria-describedby="${id}-note">
    <p class="field-help" id="${id}-note" role="status"></p>
    <ul class="people"></ul>
</div>
