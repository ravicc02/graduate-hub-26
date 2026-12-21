package cn.yanzhou.application.port.in;

import cn.yanzhou.application.command.LoginCommand;
import cn.yanzhou.application.command.PasswordCommand;
import cn.yanzhou.application.command.UserCommand;
import cn.yanzhou.application.dto.LoginResult;
import java.util.List;

public interface AccountUseCase extends SessionUseCase {
  LoginResult login(LoginCommand command);

  void createInitialAdministrator(String login, String name, String department, String password);

  void changePassword(String actorLogin, PasswordCommand command);

  void manage(String actorLogin, List<UserCommand> commands);
}
