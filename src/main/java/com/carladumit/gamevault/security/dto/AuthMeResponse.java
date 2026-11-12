package com.carladumit.gamevault.security.dto;

import java.util.List;

public record AuthMeResponse (String username, List<String> roles) { }
