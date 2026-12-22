package freehold.order.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.dynamodb.DynamoDbClient
import java.net.URI

@Configuration
class DynamoDbClientConfig {

    @Bean
    fun dynamoDbClient(
        @Value("\${aws.endpoint:}") endpoint: String,
        @Value("\${aws.region:us-east-1}") region: String
    ): DynamoDbClient {
        val builder = DynamoDbClient.builder()
            .region(Region.of(region))

        if (endpoint.isNotBlank()) {
            builder.endpointOverride(URI.create(endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
        }

        return builder.build()
    }
}
