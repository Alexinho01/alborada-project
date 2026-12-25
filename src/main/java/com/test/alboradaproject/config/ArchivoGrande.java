package com.test.alboradaproject.config;

import com.test.alboradaproject.services.BoletaService;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

// El límite del servidor corta antes de llegar al servicio: el mensaje es el mismo
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ArchivoGrande {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail muyGrande() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, BoletaService.MUY_GRANDE);
    }
}
