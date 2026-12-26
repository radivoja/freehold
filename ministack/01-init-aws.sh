#!/bin/bash
set -euo pipefail
export AWS_ACCESS_KEY_ID=test
export AWS_SECRET_ACCESS_KEY=test
echo "=== Initializing AWS resources on MiniStack ==="

if nc -z -w 2 ministack 4566 2>/dev/null; then
  # MiniStack is already running: update it directly
  AWS="aws --endpoint-url=http://ministack:4566 --region us-east-1"
  TEMP_PID=""
else
  # MiniStack only saves on a clean stop, so fill a temporary one and save it before the real one starts
  AWS="aws --endpoint-url=http://localhost:4566 --region us-east-1"
  LOG_LEVEL=WARNING python3 -m ministack &
  TEMP_PID=$!
  until $AWS sts get-caller-identity >/dev/null 2>&1; do
    kill -0 $TEMP_PID
    sleep 1
  done
fi

finish() {
  if [ -n "$TEMP_PID" ]; then
    kill $TEMP_PID
    wait $TEMP_PID || true
    [ -f "$STATE_DIR/cognito.json" ] || { echo "ERROR: MiniStack did not save its data"; exit 1; }
  fi
  echo "=== MiniStack initialization complete ==="
  exit
}

# === Every run: picks up changes to the Lambdas and permissions ===

# Post-confirmation Lambda trigger (assigns group based on custom:role)
python3 -c "import zipfile; z=zipfile.ZipFile('/tmp/post-confirmation.zip','w'); z.write('/lambda/post-confirmation/index.py','index.py'); z.close()"
$AWS lambda delete-function --function-name freehold-post-confirmation 2>/dev/null || true
POST_CONFIRM_ARN=$($AWS lambda create-function \
  --function-name freehold-post-confirmation \
  --runtime python3.11 \
  --handler index.handler \
  --zip-file fileb:///tmp/post-confirmation.zip \
  --role arn:aws:iam::000000000000:role/lambda-role \
  --environment "Variables={AWS_ENDPOINT=http://ministack:4566,AWS_REGION=us-east-1}" \
  --query 'FunctionArn' --output text)
echo "Deployed post-confirmation Lambda: $POST_CONFIRM_ARN"

# Lambda Authorizer function
python3 -c "import zipfile; z=zipfile.ZipFile('/tmp/authorizer.zip','w'); z.write('/lambda/authorizer/index.py','index.py'); z.close()"
$AWS lambda delete-function --function-name freehold-authorizer 2>/dev/null || true
LAMBDA_ARN=$($AWS lambda create-function \
  --function-name freehold-authorizer \
  --runtime python3.11 \
  --handler index.handler \
  --zip-file fileb:///tmp/authorizer.zip \
  --role arn:aws:iam::000000000000:role/lambda-role \
  --environment "Variables={AWS_ENDPOINT=http://ministack:4566,AWS_REGION=us-east-1,DYNAMODB_TABLE=rbac-permissions}" \
  --query 'FunctionArn' --output text)
echo "Deployed Lambda Authorizer: $LAMBDA_ARN"

# DynamoDB Tables (idempotent)
$AWS dynamodb create-table --table-name audit-log \
  --attribute-definitions AttributeName=pk,AttributeType=S AttributeName=sk,AttributeType=S \
  --key-schema AttributeName=pk,KeyType=HASH AttributeName=sk,KeyType=RANGE \
  --billing-mode PAY_PER_REQUEST 2>/dev/null || echo "audit-log table already exists"

$AWS dynamodb create-table --table-name rbac-permissions \
  --attribute-definitions AttributeName=group_name,AttributeType=S \
  --key-schema AttributeName=group_name,KeyType=HASH \
  --billing-mode PAY_PER_REQUEST 2>/dev/null || echo "rbac-permissions table already exists"

# Seed RBAC permission rows
$AWS dynamodb put-item --table-name rbac-permissions --item '{
  "group_name": {"S": "LANDOWNER"},
  "routes": {"L": [
    {"S": "GET /goods/*"},
    {"S": "PUT /goods/*"},
    {"S": "POST /goods/*"},
    {"S": "DELETE /goods/*"},
    {"S": "GET /marketplace/*"},
    {"S": "GET /order/*"}
  ]}
}'
$AWS dynamodb put-item --table-name rbac-permissions --item '{
  "group_name": {"S": "CUSTOMER"},
  "routes": {"L": [
    {"S": "GET /goods/*"},
    {"S": "GET /marketplace/*"},
    {"S": "POST /order/*"},
    {"S": "GET /order/*"},
    {"S": "PATCH /order/*"},
    {"S": "DELETE /order/*"}
  ]}
}'
$AWS dynamodb put-item --table-name rbac-permissions --item '{
  "group_name": {"S": "ADMIN"},
  "routes": {"L": [
    {"S": "*"}
  ]}
}'
echo "DynamoDB ready (audit-log + rbac-permissions seeded)"

$AWS dynamodb create-table --table-name buy-events \
  --attribute-definitions \
    AttributeName=landownerId,AttributeType=S \
    AttributeName=eventId,AttributeType=S \
    AttributeName=eventDate,AttributeType=S \
    AttributeName=createdAt,AttributeType=S \
  --key-schema AttributeName=landownerId,KeyType=HASH AttributeName=eventId,KeyType=RANGE \
  --global-secondary-indexes '[{
    "IndexName": "by-date",
    "KeySchema": [
      {"AttributeName": "eventDate", "KeyType": "HASH"},
      {"AttributeName": "createdAt", "KeyType": "RANGE"}
    ],
    "Projection": {"ProjectionType": "ALL"}
  }]' \
  --billing-mode PAY_PER_REQUEST 2>/dev/null || echo "buy-events table already exists"

# SQS
$AWS sqs create-queue --queue-name order-events
$AWS sqs create-queue --queue-name order-cancelled-events
echo "SQS ready"

# S3 Buckets (idempotent)
$AWS s3 mb s3://freehold-invoices 2>/dev/null || echo "freehold-invoices bucket already exists"
$AWS s3 mb s3://freehold-spa 2>/dev/null || echo "freehold-spa bucket already exists"

# SPA bucket: website hosting + public read
$AWS s3 website s3://freehold-spa --index-document index.html --error-document index.html
$AWS s3api put-bucket-policy --bucket freehold-spa --policy '{
  "Version": "2012-10-17",
  "Statement": [{
    "Sid": "PublicRead",
    "Effect": "Allow",
    "Principal": "*",
    "Action": "s3:GetObject",
    "Resource": "arn:aws:s3:::freehold-spa/*"
  }]
}'
echo "S3 ready"

# === First run only: goods and orders in Postgres refer to these user IDs, so they must not change ===
# Edits below take effect only after starting over with: docker compose down -v
if [ -f /init/cognito-config.env ]; then
  . /init/cognito-config.env
  if $AWS cognito-idp describe-user-pool --user-pool-id "${COGNITO_USER_POOL_ID:-none}" >/dev/null 2>&1 &&
     $AWS apigatewayv2 get-stage --api-id "${API_GATEWAY_ID:-none}" --stage-name prod >/dev/null 2>&1; then
    echo "Keeping the existing users and API"
    finish
  fi
fi

# Cognito User Pool
POOL_ID=$($AWS cognito-idp create-user-pool \
  --pool-name freehold-users \
  --auto-verified-attributes email \
  --policies '{"PasswordPolicy":{"MinimumLength":6,"RequireUppercase":false,"RequireLowercase":false,"RequireNumbers":false,"RequireSymbols":false}}' \
  --schema '[{"Name":"email","Required":true,"Mutable":true},{"Name":"custom:role","AttributeDataType":"String","Mutable":true}]' \
  --query 'UserPool.Id' --output text)
echo "Created User Pool: $POOL_ID"

# Cognito App Client (SPA - no secret)
CLIENT_ID=$($AWS cognito-idp create-user-pool-client \
  --user-pool-id $POOL_ID \
  --client-name freehold-spa \
  --no-generate-secret \
  --explicit-auth-flows ALLOW_USER_SRP_AUTH ALLOW_REFRESH_TOKEN_AUTH ALLOW_USER_PASSWORD_AUTH \
  --query 'UserPoolClient.ClientId' --output text)
echo "Created App Client: $CLIENT_ID"

# Persist Cognito config for other services
cat > /init/cognito-config.env <<EOF
COGNITO_USER_POOL_ID=$POOL_ID
COGNITO_CLIENT_ID=$CLIENT_ID
COGNITO_ENDPOINT=http://ministack:4566
COGNITO_ISSUER_URI=https://cognito-idp.us-east-1.amazonaws.com/$POOL_ID
COGNITO_JWK_SET_URI=http://ministack:4566/$POOL_ID/.well-known/jwks.json
EOF
echo "Wrote cognito-config.env"

# Cognito Groups (RBAC roles)
$AWS cognito-idp create-group --user-pool-id $POOL_ID --group-name LANDOWNER
$AWS cognito-idp create-group --user-pool-id $POOL_ID --group-name CUSTOMER
$AWS cognito-idp create-group --user-pool-id $POOL_ID --group-name ADMIN
echo "Created Cognito Groups: LANDOWNER, CUSTOMER, ADMIN"

# Attach Lambda trigger to Cognito User Pool
$AWS cognito-idp update-user-pool \
  --user-pool-id $POOL_ID \
  --lambda-config "PostConfirmation=$POST_CONFIRM_ARN"
echo "Attached post-confirmation trigger to User Pool"

# DynamoDB freehold-users table (must exist before seeding users; old rows belong to an old pool)
$AWS dynamodb delete-table --table-name freehold-users >/dev/null 2>&1 || true
$AWS dynamodb create-table --table-name freehold-users \
  --attribute-definitions AttributeName=userId,AttributeType=S \
  --key-schema AttributeName=userId,KeyType=HASH \
  --billing-mode PAY_PER_REQUEST

# Test users — create in Cognito, assign group, fetch sub, seed DynamoDB
LANDOWNER_IDS=""
CREATED_AT=$(date -u +%Y-%m-%dT%H:%M:%SZ)

for USER_ENTRY in landowner@freehold.com:LANDOWNER landowner2@freehold.com:LANDOWNER landowner3@freehold.com:LANDOWNER customer@freehold.com:CUSTOMER customer2@freehold.com:CUSTOMER customer3@freehold.com:CUSTOMER admin@freehold.com:ADMIN; do
  USER_EMAIL="${USER_ENTRY%%:*}"
  USER_ROLE="${USER_ENTRY##*:}"

  $AWS cognito-idp admin-create-user \
    --user-pool-id $POOL_ID \
    --username "$USER_EMAIL" \
    --temporary-password '111111' \
    --user-attributes Name=email,Value="$USER_EMAIL" Name=email_verified,Value=true \
    --message-action SUPPRESS

  $AWS cognito-idp admin-set-user-password \
    --user-pool-id $POOL_ID \
    --username "$USER_EMAIL" \
    --password '111111' \
    --permanent

  $AWS cognito-idp admin-add-user-to-group \
    --user-pool-id $POOL_ID \
    --username "$USER_EMAIL" \
    --group-name "$USER_ROLE"

  USER_SUB=$($AWS cognito-idp admin-get-user \
    --user-pool-id $POOL_ID \
    --username "$USER_EMAIL" \
    --query "UserAttributes[?Name=='sub'].Value | [0]" --output text)

  $AWS dynamodb put-item --table-name freehold-users --item "{
    \"userId\": {\"S\": \"$USER_SUB\"},
    \"email\": {\"S\": \"$USER_EMAIL\"},
    \"displayName\": {\"S\": \"$USER_EMAIL\"},
    \"role\": {\"S\": \"$USER_ROLE\"},
    \"createdAt\": {\"S\": \"$CREATED_AT\"}
  }"

  if [ "$USER_ROLE" = "LANDOWNER" ]; then
    LANDOWNER_IDS="${LANDOWNER_IDS:+$LANDOWNER_IDS,}$USER_SUB"
  fi
done
echo "SEED_LANDOWNER_IDS=$LANDOWNER_IDS" >> /init/cognito-config.env
echo "Created test users and seeded freehold-users table (password: 111111)"

# API Gateway v2 (HTTP API)
API_ID=$($AWS apigatewayv2 create-api \
  --name freehold-api \
  --protocol-type HTTP \
  --query 'ApiId' --output text)
echo "Created API Gateway: $API_ID"
echo "API_GATEWAY_ID=$API_ID" >> /init/cognito-config.env

# Integration: Goods service
GOODS_INT=$($AWS apigatewayv2 create-integration \
  --api-id $API_ID \
  --integration-type HTTP_PROXY \
  --integration-method ANY \
  --integration-uri http://goods:8090 \
  --payload-format-version 1.0 \
  --query 'IntegrationId' --output text)
echo "Created Goods integration: $GOODS_INT"

# Integration: Marketplace service
MARKET_INT=$($AWS apigatewayv2 create-integration \
  --api-id $API_ID \
  --integration-type HTTP_PROXY \
  --integration-method ANY \
  --integration-uri http://marketplace:8091 \
  --payload-format-version 1.0 \
  --query 'IntegrationId' --output text)
echo "Created Market integration: $MARKET_INT"

# Integration: Order service
ORDER_INT=$($AWS apigatewayv2 create-integration \
  --api-id $API_ID \
  --integration-type HTTP_PROXY \
  --integration-method ANY \
  --integration-uri http://order:8093 \
  --payload-format-version 1.0 \
  --query 'IntegrationId' --output text)
echo "Created Order integration: $ORDER_INT"

# Lambda Authorizer on API Gateway (replaces JWT Authorizer)
# No caching (ttl 0): the identity source is the same for everyone, so one caller's answer would be used for all
AUTHORIZER_ID=$($AWS apigatewayv2 create-authorizer \
  --api-id $API_ID \
  --authorizer-type REQUEST \
  --authorizer-uri "arn:aws:apigateway:us-east-1:lambda:path/2015-03-31/functions/$LAMBDA_ARN/invocations" \
  --authorizer-payload-format-version 2.0 \
  --enable-simple-responses \
  --identity-source '$context.accountId' \
  --authorizer-result-ttl-in-seconds 0 \
  --name rbac-authorizer \
  --query 'AuthorizerId' --output text)
echo "Created Lambda Authorizer: $AUTHORIZER_ID"

# Routes (all protected by Lambda Authorizer)
$AWS apigatewayv2 create-route \
  --api-id $API_ID \
  --route-key 'ANY /goods/{proxy+}' \
  --target integrations/$GOODS_INT \
  --authorization-type CUSTOM \
  --authorizer-id $AUTHORIZER_ID
echo "Created route /goods/{proxy+} (Lambda authorizer)"

$AWS apigatewayv2 create-route \
  --api-id $API_ID \
  --route-key 'ANY /goods' \
  --target integrations/$GOODS_INT \
  --authorization-type CUSTOM \
  --authorizer-id $AUTHORIZER_ID
echo "Created route /goods (Lambda authorizer)"

$AWS apigatewayv2 create-route \
  --api-id $API_ID \
  --route-key 'ANY /marketplace/{proxy+}' \
  --target integrations/$MARKET_INT \
  --authorization-type CUSTOM \
  --authorizer-id $AUTHORIZER_ID
echo "Created route /marketplace/{proxy+} (Lambda authorizer)"

$AWS apigatewayv2 create-route \
  --api-id $API_ID \
  --route-key 'ANY /order/{proxy+}' \
  --target integrations/$ORDER_INT \
  --authorization-type CUSTOM \
  --authorizer-id $AUTHORIZER_ID
echo "Created route /order/{proxy+} (Lambda authorizer)"

# CloudFront distribution for SPA
CF_ID=$($AWS cloudfront create-distribution \
  --origin-domain-name freehold-spa.s3.amazonaws.com \
  --default-root-object index.html \
  --query 'Distribution.Id' --output text)
echo "Created CloudFront distribution: $CF_ID"

# Deploy
$AWS apigatewayv2 create-stage \
  --api-id $API_ID \
  --stage-name prod \
  --auto-deploy
echo "Deployed API Gateway to prod stage"

finish
