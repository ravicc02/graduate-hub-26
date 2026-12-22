package cn.yanzhou.application.observation;

import java.lang.annotation.*;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface TrackBehavior {
  Event value();
  enum Event { WORKSPACE_READ, RECORD_COMMAND, ACADEMIC_BATCH }
}
