<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="name" required="true" %>
<%@ attribute name="sameAsApp" type="java.lang.Boolean" description="Offers to have no theme of its own" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- Each theme as a tiny chat in its own colours. --%>
<div class="theme-choices">
    <c:if test="${sameAsApp}">
        <label class="theme-choice theme-choice-app">
            <input class="visually-hidden" type="radio" name="${name}" value="">
            <span class="theme-picture" aria-hidden="true"><i></i><i></i></span>
            <span>Same as the app</span>
        </label>
    </c:if>
    <c:forTokens items="Sky,Mint,Rose,Lavender,Sunset,Stone" delims="," var="theme">
        <label class="theme-choice">
            <input class="visually-hidden" type="radio" name="${name}" value="${fn:toUpperCase(theme)}">
            <span class="theme-picture" data-theme="${fn:toUpperCase(theme)}" aria-hidden="true"><i></i><i></i></span>
            <span>${theme}</span>
        </label>
    </c:forTokens>
</div>
