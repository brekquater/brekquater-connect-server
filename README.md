# brekquater-connect-server

Checks access tokens the same way in every Brekquater backend, and gets tokens for calls between backends. The part
for web and Android apps is [brekquater-connect-client](https://github.com/brekquater/brekquater-connect-client).

| Folder | What |
|---|---|
| `contract/` | The rules, with a test token for each. Any language can be checked against them |
| `java/` | `brekquater-connect-spring-boot-starter`, for Java and Kotlin on Spring Boot 4 |

A Go backend would get its own folder and has to pass the same cases.

## Use it

```xml
<dependency>
  <groupId>com.brekquater</groupId>
  <artifactId>brekquater-connect-spring-boot-starter</artifactId>
  <version>0.1.0</version>
</dependency>
```

```yaml
brekquater:
  connect:
    issuers:
      people:
        uri: https://id.example.com/realms/apps
        audience: orders-api
    public-paths: /v1/status
```

That is enough: every other path needs a valid token. With its own rules, an application writes

```java
@Bean
SecurityFilterChain api(HttpSecurity http, Connect connect) throws Exception {
    connect.secure(http);
    return http.authorizeHttpRequests(requests -> requests
            .requestMatchers("/v1/admin/**").hasAuthority("SCOPE_admin")
            .anyRequest().authenticated()).build();
}
```

An application that signs its own tokens declares a `TrustedIssuer` bean. Several issuers
work side by side.

To call another API with this application's own token:

```yaml
brekquater:
  connect:
    client:
      token-uri: https://id.example.com/realms/apps/protocol/openid-connect/token
      id: orders
      secret: ${CONNECT_CLIENT_SECRET}
      calls: https://api.example.com/v1
```

```java
RestClient api = RestClient.builder().requestInterceptor(serviceTokens).build();
```

Only addresses under `calls` ever receive the token.

## Contributions

We do not accept contributions here, so pull requests from others are closed. You are welcome to fork this repository and
build your own packages from it, under the terms of the licence. Please publish them under your own name, not `com.brekquater`.

## Security

Please report a vulnerability privately, as [SECURITY.md](SECURITY.md) describes, and never in a public issue.

## Build

`cd java && ./mvnw clean verify`, with JDK 21 or newer.

## Release

1. Raise `<version>` in `java/pom.xml` and in this file, in a pull request.
2. After the merge, push the tag `v<version>` on `master`. The Release workflow uploads it, signed.
3. Press Publish on [central.sonatype.com](https://central.sonatype.com/publishing). A published version cannot be
   changed any more.

## Licence

Apache-2.0. See [LICENSE](LICENSE).
