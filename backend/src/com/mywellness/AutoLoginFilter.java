package com.mywellness;

import javax.servlet.*;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.io.IOException;

public class AutoLoginFilter implements Filter {
    private final AuthDAO authDao = new AuthDAO();

    @Override
    public void init(FilterConfig filterConfig) { authDao.ensureSchema(); }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        if (request instanceof HttpServletRequest) {
            HttpServletRequest req = (HttpServletRequest) request;
            HttpSession session = req.getSession(false);
            if (session == null || session.getAttribute("userId") == null) {
                Cookie[] cookies = req.getCookies();
                if (cookies != null) {
                    for (Cookie c : cookies) {
                        if ("MW_AUTH".equals(c.getName())) {
                            AuthDAO.User u = authDao.resolveUserByToken(c.getValue());
                            if (u != null) {
                                HttpSession s = req.getSession(true);
                                s.setAttribute("userId", u.id);
                                s.setAttribute("username", u.username);
                            }
                            break;
                        }
                    }
                }
            }
        }
        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {}
}
