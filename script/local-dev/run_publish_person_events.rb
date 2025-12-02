#!/usr/bin/env ruby

require "base64"
require "json"
require "securerandom"
require "time"

def time_to_nanos(ts)
  ts.to_i * (10**9) + ts.nsec
end

seconds_in_a_year = 60*60*24*365.25

batch_size = (10..20)
batches = 20
env = { "AWS_ACCESS_KEY_ID" => "key-id", "AWS_SECRET_ACCESS_KEY" => "key" }

def make_person_event_message(person_id, tenant_id, action, occurred_at)
  <<~EOF
    {
        "version": "1.0",
        "payload": {
            "schema": {
                "type": "struct",
                "fields": [],
                "optional": false,
                "name": "db_hostname_51542_drip_staging.public.person_events.Envelope"
            },
            "payload": {
                "before": null,
                "after": {
                    "tenant_id": #{tenant_id},
                    "person_id": #{person_id},
                    "action": "#{action}",
                    "normalized_action": "#{action}",
                    "occurred_at": #{occurred_at},
                    "source": "drip",
                    "properties": "{}"
                },
                "source": {
                    "version": "1.0",
                    "name": "drip_staging_PersonEventDispatcher/person_events"
                },
                "op": "c",
                "ts_ms": 1684431154128
            }
        }
    }
  EOF
end

def make_tenant_event_message(person_id, tenant_id, action, occurred_at, tenant_id, email_id)
  <<~EOF
    {
        "version": "1.0",
        "payload": {
            "schema": {
                "type": "struct",
                "fields": [],
                "optional": false,
                "name": "db_hostname_51542_drip_staging.public.tenant_events.Envelope"
            },
            "payload": {
                "before": null,
                "after": {
                    "tenant_id": #{tenant_id},
                    "person_id": #{person_id},
                    "action": "#{action}",
                    "occurred_at": #{occurred_at},
                    "tenant_id": #{tenant_id},
                    "email_id": #{email_id}
                },
                "source": {
                    "version": "1.0",
                    "name": "api"
                },
                "op": "c",
                "ts_ms": 1684431154128
            }
        }
    }
  EOF
end

def make_ignored_message
  <<~EOF
    {
        "version": "1.0",
        "payload": {
            "schema": {
                "type": "struct",
                "fields": [],
                "optional": false,
                "name": "db_hostname_51542_drip_staging.public.ignored.Envelope"
            },
            "payload": {
                "before": {
                  "doesn't": "matter"
                },
                "after": {
                  "i'm": "ignored!"
                },
                "source": {
                    "version": "1.0",
                    "name": "api"
                },
                "op": "c",
                "ts_ms": 1684431154128
            }
        }
    }
  EOF
end

def make_invalid_message
  <<~EOF
    {
        "version": "1.0",
        "payload": {
            "schema": {
                "type": "struct",
                "fields": [],
                "optional": false,
                "name": "db_hostname_51542_drip_staging.public.person_events.Envelope"
            },
            "payload": {
                "before": null,
                "after": {
                  "i'm": "invalid!"
                },
                "source": {
                    "version": "1.0",
                    "name": "api"
                },
                "op": "c",
                "ts_ms": 1684431154128
            }
        }
    }
  EOF

end

def wrap_messages(messages)
  <<~EOF
    {
      "data": [
        #{messages.join(",\n")}
      ]
    }
  EOF
end

total = 0

batches.times do |batch|
  person_id = rand(1_000_000..9_999_999)
  tenant_id = rand(1_000_000..9_999_999)

  count = {
    se: 0,
    de: 0,
    ig: 0,
    iv: 0
  }

  messages =
    (0..rand(batch_size)).map do |i|
      case rand
      when (0.0...0.425)
        count[:se] += 1

        action = SecureRandom.hex
        occurred_at = time_to_nanos(Time.now - rand(seconds_in_a_year))

        make_person_event_message(person_id, tenant_id, action, occurred_at)
      when (0.425...0.85)
        count[:de] += 1

        action = SecureRandom.hex
        occurred_at = time_to_nanos(Time.now - rand(seconds_in_a_year))
        tenant_id = rand(1_000_000..9_999_999)
        email_id = rand(1_000_000..9_999_999)

        make_tenant_event_message(person_id, tenant_id, action, occurred_at, tenant_id, email_id)
      #when (0.85...0.95)
      else
        count[:ig] += 1

        make_ignored_message
      #else
      #  count[:iv] += 1

      #  make_invalid_message
      end
    end

  wrapped = wrap_messages(messages)
  JSON.parse(wrapped) # ensure valid
  encoded = Base64.encode64(wrapped)

  puts "Putting batch of #{count.inspect} messages..."
  cmd = [
    "aws", "--endpoint-url=http://localhost:4566", "kinesis", "put-record",
      "--stream-name", "chronicle-development-stream",
      "--data", "'#{encoded}'",
      "--partition-key", person_id.to_s
    ].join(" ")

  system(env, cmd)
  total += messages.length
end

puts "Put #{total} messages."
