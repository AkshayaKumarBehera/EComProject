-- ============================================================================
-- Registered OAuth2 clients, for the OCC compatibility surface.
--
-- The OCC contract secures every endpoint with oauth2_password and
-- oauth2_client_credentials. Without somewhere to register a client there is no
-- way to honour that: requiring a token on an endpoint nobody can get a token
-- for is not security, it is an outage.
--
-- A table rather than configuration because a secret in a properties file is a
-- secret in the repository, in every container image and in every developer's
-- shell history. Stored hashed for the same reason customer passwords are:
-- a leaked table must not hand over the credentials themselves.
-- ============================================================================

CREATE TABLE oauth_client (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    client_id       VARCHAR(120) NOT NULL UNIQUE,
    secret_hash     VARCHAR(100) NOT NULL,
    display_name    VARCHAR(200) NOT NULL,

    -- Which grants this client may use. A storefront needs client_credentials
    -- for anonymous browsing and password for sign-in; a back-office integration
    -- needs neither and should be refused both.
    grants          VARCHAR(200) NOT NULL DEFAULT 'client_credentials',

    -- Space-delimited, as OAuth2 defines them. `basic` is read access to the
    -- catalogue; anything more is a separate decision.
    scopes          VARCHAR(200) NOT NULL DEFAULT 'basic',

    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                    CHECK (status IN ('ACTIVE','SUSPENDED')),
    last_used_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    row_version     BIGINT NOT NULL DEFAULT 0
);

COMMENT ON TABLE oauth_client IS
    'Clients allowed to obtain tokens from /authorizationserver/oauth/token. '
    'Exists for the OCC surface; the native storefront uses its own auth.';

COMMENT ON COLUMN oauth_client.secret_hash IS
    'BCrypt. A leaked table must not hand over usable credentials.';
