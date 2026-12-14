package com.minipay.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/** Swagger UI: http://localhost:8080/swagger-ui/index.html  (click "Authorize" and paste the JWT). */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "MiniPay API",
        version = "1.0",
        description = "Digital wallet: add money, send money to other users with safe (all-or-nothing) "
                + "transfers, and see your transaction history."))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
