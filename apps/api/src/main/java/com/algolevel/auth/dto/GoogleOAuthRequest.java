package com.algolevel.auth.dto;

public record GoogleOAuthRequest(String idToken, String code, String redirectUri) {}
