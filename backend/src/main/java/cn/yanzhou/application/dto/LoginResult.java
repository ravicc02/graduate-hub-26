package cn.yanzhou.application.dto;

public record LoginResult(UserView user, long authenticationVersion) {}
