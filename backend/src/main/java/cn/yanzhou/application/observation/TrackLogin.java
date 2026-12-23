package cn.yanzhou.application.observation;

import java.lang.annotation.*;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface TrackLogin {
  Channel channel();
  Action action() default Action.LOGIN;

  enum Channel { SESSION, JWT }
  enum Action { LOGIN, LOGOUT }
}
