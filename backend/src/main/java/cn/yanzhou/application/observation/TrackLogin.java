package cn.yanzhou.application.observation;

import java.lang.annotation.*;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface TrackLogin {
  Channel value();
  enum Channel { JWT, SESSION }
}
