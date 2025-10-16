package com.example.bangnc.filter;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
@WebFilter("/*")
public class IPFilter implements Filter {

    private static final List<String> allowedIPs = new ArrayList<>();

    static {
        allowedIPs.add("192.168.100.25");
        allowedIPs.add("192.168.100.14");
        allowedIPs.add("192.168.100.11");
//        allowedIPs.add("192.168.100.20");
        allowedIPs.add("0:0:0:0:0:0:0:1");
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String clientIP = request.getRemoteAddr();

        if (!isAllowed(clientIP)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write("Access denied from your IP address: " + clientIP);
            return;
        }

        chain.doFilter(req, res);
    }

    private boolean isAllowed(String clientIP) {
        return allowedIPs.contains(clientIP);
    }

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // Khởi tạo các tài nguyên hoặc cấu hình cho filter
    }

    @Override
    public void destroy() {
        // Đóng các tài nguyên hoặc làm sạch khi filter bị hủy
    }
}

