#!/usr/bin/env bash

aws --endpoint-url=http://localhost:4566 kinesis create-stream --stream-name chronicle-development-stream --shard-count  2

msg=$(cat <<-EndOfMessage
{
    "data": [
        {
            "version": "1.0",
            "type": "tenant_events",
            "payload": {
                "tenant_id": 1,
                "person_id": 1,
                "action": "chris test",
                "occurred_at": 1493147774937000000
            }
        }
    ]
}
EndOfMessage
    )

# messages sent to Kinesis through the CLI need to be base64 encoded
b64msg=$(echo -n "${msg}" | base64)
echo "${b64msg}"

for i in {0..10};
do
AWS_PAGER="" aws --endpoint-url=http://localhost:4566 kinesis put-record --stream-name chronicle-development-stream --data "${b64msg}" --partition-key "${i}"
done;