# ZTS ABAC access checks

ZTS can send `/zts/v1/access` checks for User and Service principals to an
attribute based policy evaluator. The initial evaluator calls an OPA Data API
decision endpoint. This is an opt-in, centralized access check; ZTS's token,
certificate, bundle delivery, and other internal authorization paths continue
to use their existing RBAC checks.

Set these ZTS properties to enable it for resource domains you choose:

```properties
athenz.zts.abac_domains=reports,finance
athenz.zts.abac_opa_url=http://127.0.0.1:8181/v1/data/athenz/authz/allow
athenz.zts.abac_user_attributes=employee
```

`abac_domains` is an exact, comma-separated list of resource domains. An empty
list (the default) leaves every request on the existing RBAC path. The OPA URL
is required when the list is nonempty, unless `athenz.zts.abac_evaluator_class`
names another `AbacAccessEvaluator` implementation with a public no-argument
constructor. `abac_user_attributes` is optional;
every name must be a boolean attribute supported by the configured user
authority. A role or access token principal still uses RBAC. The existing
`principal` and `domain` query parameters retain their meaning; the checked
principal's attributes are retrieved from the configured authority and the
ZTS domain cache, never from request parameters.

ZTS sends a POST body of the following shape to the configured OPA endpoint:

```json
{
  "input": {
    "action": "read",
    "resource": "reports:document.123",
    "resourceDomain": "reports",
    "resourceDomainTags": {"classification": ["internal"]},
    "caseSensitive": false,
    "subject": {
      "type": "user",
      "domain": "user",
      "name": "alice",
      "fullName": "user.alice",
      "state": "ACTIVE",
      "attributes": {"employee": true}
    }
  }
}
```

`subject.type` is `user` for the configured user domain and `service` for
other User/Service identities. Service subjects have `tags` from their signed
ZMS `ServiceIdentity` instead of `attributes`. `resourceDomainTags` are the resource
**domain** tags from signed ZMS data; resource-specific attributes can live in
the OPA policy's own data. When available, `subject.ip` and
`subject.applicationId` are included. For cross-domain checks, `trustDomain`
is included. `action` and `resource` retain the caller's case, so the policy
can interpret `caseSensitive` explicitly. Credentials and certificate
contents are never sent.

A Rego policy at the URL above could start with:

```rego
package athenz.authz

default allow := false

allow if {
    input.action == "read"
    input.resourceDomain == "reports"
    input.subject.type == "user"
    input.subject.attributes.employee
    input.resourceDomainTags.classification[_] == "internal"
}

allow if {
    input.action == "read"
    input.resourceDomain == "reports"
    input.subject.type == "service"
    input.subject.tags.environment[_] == "prod"
}
```

Only an HTTP 200 response containing the JSON boolean `{"result":true}`
grants access. A false, missing, malformed, or unavailable decision denies the
request. ZTS uses a one-second connection timeout and a two-second request
timeout, with no RBAC fallback for an enabled domain. Keep the OPA endpoint on
loopback or use HTTPS, and load its policies before enabling a domain.

The policy bundle distribution added in PR #3602 can supply Rego and data to
OPA, but this feature does not change how ZMS stores bundles or how ZTS serves
them. A different evaluator can implement `AbacAccessEvaluator` and be
configured without changing the `/access` routing or the attribute input
contract.
