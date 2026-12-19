package picklab.backend.common.config

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.PropertyNamingStrategies
import io.swagger.v3.core.jackson.ModelResolver
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import org.springdoc.core.models.GroupedOpenApi
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class SwaggerConfig {
    @Bean
    fun generalApiDocs(): GroupedOpenApi =
        GroupedOpenApi
            .builder()
            .group("general")
            .displayName("일반 API")
            .pathsToExclude("/v1/admin/**")
            .build()

    @Bean
    fun adminApiDocs(): GroupedOpenApi =
        GroupedOpenApi
            .builder()
            .group("admin")
            .displayName("관리자")
            .pathsToMatch("/v1/admin/**")
            .build()

    @Bean
    fun openAPI(): OpenAPI =
        OpenAPI()
            .components(
                Components()
                    .addSecuritySchemes(
                        "AccessToken",
                        SecurityScheme()
                            .type(SecurityScheme.Type.HTTP)
                            .scheme("bearer")
                            .bearerFormat("JWT"),
                    ),
            ).info(configurationInfo())
            .addSecurityItem(SecurityRequirement().addList("AccessToken"))

    private fun configurationInfo(): Info =
        Info()
            .title("PickLab API")
            .description("PickLab API 명세서")
            .version("v1.0.0")

    @Bean
    fun modelResolver(objectMapper: ObjectMapper): ModelResolver {
        objectMapper.propertyNamingStrategy = PropertyNamingStrategies.SNAKE_CASE
        return ModelResolver(objectMapper)
    }
}
