# Reader

```
> sbt "project reader" run
```

Person Events
```
> curl --request GET \
  --url http://localhost:8080/tenant/1/person/1/personEvents \
  --header 'accept: */*'
```

Recent Activity
```
> curl --request GET \
  --url 'http://localhost:8080/tenant/1/recentActivity?limit=100&lowerBound=0&upperBound=1688064512000' \
  --header 'accept: */*'
```

Source Actions
```
> curl --request GET \
  --url http://localhost:8080/tenant/1/source_actions \
  --header 'accept: */*'
```

You can also verify that the healthcheck returns a 200 with:

```
> curl -v localhost:8080/status
```
