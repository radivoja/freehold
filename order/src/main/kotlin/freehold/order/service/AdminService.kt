package freehold.order.service

import freehold.order.api.AdminUserResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import software.amazon.awssdk.services.dynamodb.DynamoDbClient
import software.amazon.awssdk.services.dynamodb.model.ScanRequest

@Service
class AdminService(
    private val dynamoDbClient: DynamoDbClient,
    @Value("\${dynamodb.users-table:freehold-users}") private val usersTable: String
) {

    fun listUsers(): List<AdminUserResponse> {
        val response = dynamoDbClient.scan(
            ScanRequest.builder().tableName(usersTable).build()
        )

        return response.items().map { item ->
            AdminUserResponse(
                sub = item["userId"]?.s() ?: "",
                email = item["email"]?.s() ?: "",
                role = item["role"]?.s(),
                createdAt = item["createdAt"]?.s()
            )
        }
    }
}
