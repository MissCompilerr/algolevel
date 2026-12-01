package com.algolevel.auth.dto;

public record CsrfTokenResponse(String token, String headerName) {}
