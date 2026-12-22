package freehold.order.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.client.RestClient

@Configuration
class GoodsClientConfig {

    @Bean
    fun goodsRestClient(@Value("\${goods.service.url}") baseUrl: String, @Value("\${goods.service.secret}") secret: String):
    RestClient = RestClient.builder()
            .baseUrl(baseUrl)
            .defaultHeader("X-Service-Secret", secret)
            // pass the user's login on to goods
            .requestInterceptor { request, body, execution ->
                val jwt = SecurityContextHolder.getContext().authentication!!.principal as Jwt
                request.headers.setBearerAuth(jwt.tokenValue)
                execution.execute(request, body)
            }
            .build()
}
