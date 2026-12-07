<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
    if (session.getAttribute("pseudo") != null) {
        response.sendRedirect(request.getContextPath() + "/Dashboard");
    } else {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
    }
%>
