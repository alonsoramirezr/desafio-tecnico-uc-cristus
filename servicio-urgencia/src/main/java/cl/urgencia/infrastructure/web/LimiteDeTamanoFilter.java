package cl.urgencia.infrastructure.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

/** Corta la lectura de una petición que supera el máximo, aunque no haya declarado su tamaño (FR36). */
@Component
public class LimiteDeTamanoFilter extends OncePerRequestFilter {

    private static final int MAXIMO_BYTES = 10 * 1024;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chain.doFilter(new PeticionLimitada(request), response);
    }

    /** Spring cuenta los bytes a medida que se leen y avisa cuando se supera el máximo. */
    private static class PeticionLimitada extends ContentCachingRequestWrapper {

        PeticionLimitada(HttpServletRequest request) {
            super(request, MAXIMO_BYTES);
        }

        @Override
        protected void handleContentOverflow(int maximo) {
            throw new PeticionDemasiadoGrandeException(maximo);
        }
    }
}
