package cn.yanzhou.application.port.in;

public interface SessionUseCase {
  String loginName(String login);

  long authenticationVersion(String login);
}
