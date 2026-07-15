package com.kat.common.constants;

public final class AuthConstants {
    private AuthConstants() {
    }

    public static final String TOKEN_TYPE_BEARER = "Bearer";
    public static final String BEARER_PREFIX = TOKEN_TYPE_BEARER + " ";

    public static final String AUTH_SESSION_KEY_PREFIX = "auth:session:";
    public static final String OAUTH2_STATE_KEY_PREFIX = "auth:oauth2:state:";

    public static final String CLAIM_JTI = "jti";
    public static final String CLAIM_USERNAME = "username";
    public static final String CLAIM_TOKEN_VERSION = "tokenVersion";

    public static final String AUTH_LOGIN_PATH = "/auth/login";
    public static final String GITHUB_OAUTH2_AUTHORIZE_PATH = "/auth/oauth2/github/authorize";
    public static final String GITHUB_OAUTH2_LOGIN_PATH = "/auth/oauth2/github/login";

    public static final String JWT_SECRET_PROPERTY = "${app.jwt.secret}";
    public static final String JWT_EXPIRATION_PROPERTY = "${app.jwt.expiration:2h}";
    public static final String SESSION_TTL_PROPERTY = "${app.auth.session-ttl:7d}";
}
