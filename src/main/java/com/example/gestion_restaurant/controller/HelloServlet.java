package com.example.gestion_restaurant.controller;

import com.example.gestion_restaurant.config.DatabaseConnect;
import com.example.gestion_restaurant.model.*;
import com.example.gestion_restaurant.security.Csrf;
import com.example.gestion_restaurant.security.PasswordUtil;
import com.example.gestion_restaurant.util.Html;

import java.io.*;

import jakarta.servlet.http.*;
import jakarta.servlet.annotation.*;

@WebServlet(name = "helloServlet", value = "/hello-servlet")
public class HelloServlet extends HttpServlet {
    private String message;

    public void init() {
        message = "Hello World!";
    }

    public void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("text/html");

        // Hello
        PrintWriter out = response.getWriter();
        out.println("<html><body>");
        out.println("<h1>" + message + "</h1>");
        out.println("</body></html>");
    }

    public void destroy() {
    }
}