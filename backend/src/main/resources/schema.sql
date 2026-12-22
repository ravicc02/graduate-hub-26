CREATE TABLE IF NOT EXISTS accounts (
 login varchar(64) primary key, display_name varchar(64) not null, role varchar(12) not null,
 passhash varchar(100) not null, department varchar(100) not null default '', active boolean not null default true,
 token_version bigint not null default 0
);
SET @has_token_version = (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema=DATABASE() AND table_name='accounts' AND column_name='token_version'
);
SET @token_version_migration = IF(
  @has_token_version=0,
  'ALTER TABLE accounts ADD COLUMN token_version bigint not null default 0',
  'SELECT 1'
);
PREPARE token_version_statement FROM @token_version_migration;
EXECUTE token_version_statement;
DEALLOCATE PREPARE token_version_statement;
CREATE TABLE IF NOT EXISTS revoked_tokens (
 token_id char(36) primary key, expires_at datetime(6) not null, index by_expiry(expires_at)
);
CREATE TABLE IF NOT EXISTS records (
 id bigint primary key auto_increment, kind varchar(64) not null, owner varchar(64) not null,
 content json not null, state varchar(24) not null, steps json not null, stage int not null default 0,
 version int not null default 0, removed boolean not null default false,
 created datetime default current_timestamp, updated datetime default current_timestamp on update current_timestamp,
 index by_kind(kind,removed), index by_owner(owner,kind)
);
CREATE TABLE IF NOT EXISTS events (
 id bigint primary key auto_increment, rid bigint not null, actor varchar(64) not null, action varchar(100) not null,
 note text not null, happened datetime default current_timestamp, index by_record(rid)
);
CREATE TABLE IF NOT EXISTS attachments (
 id char(36) primary key, uploader varchar(64) not null, filename varchar(255) not null, bytes longblob not null,
 created datetime default current_timestamp
);
CREATE TABLE IF NOT EXISTS messages (
 id bigint primary key auto_increment, recipient varchar(64) not null, rid bigint, title varchar(255) not null,
 seen boolean default false, created datetime default current_timestamp, index by_recipient(recipient)
);
CREATE TABLE IF NOT EXISTS counters (prefix varchar(128) primary key, n int not null);
CREATE TABLE IF NOT EXISTS login_logs (
 id bigint primary key auto_increment, user_id varchar(64), username varchar(64), action varchar(20),
 login_type tinyint, login_status boolean, fail_reason varchar(512), ip varchar(45),
 ip_location varchar(128), user_agent varchar(512), device_type varchar(32), device_id varchar(128),
 os varchar(64), browser varchar(64), app_version varchar(32), session_id varchar(512),
 attempted_login varchar(64), actor_login varchar(64), channel varchar(16) not null,
 succeeded boolean not null, error_code varchar(32),
 duration_ms bigint not null, request_id char(36) not null, occurred_at datetime(6) not null,
 created_at datetime(6), updated_at datetime(6),
 index by_time(occurred_at,id), index by_actor(actor_login,occurred_at)
);
SET @has_login_log_user_id = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='user_id');
SET @ddl_login_log_user_id = IF(@has_login_log_user_id=0, 'ALTER TABLE login_logs ADD COLUMN user_id varchar(64) NULL', 'SELECT 1');
PREPARE login_log_user_id_statement FROM @ddl_login_log_user_id;
EXECUTE login_log_user_id_statement;
DEALLOCATE PREPARE login_log_user_id_statement;
SET @has_login_log_username = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='username');
SET @ddl_login_log_username = IF(@has_login_log_username=0, 'ALTER TABLE login_logs ADD COLUMN username varchar(64) NULL', 'SELECT 1');
PREPARE login_log_username_statement FROM @ddl_login_log_username;
EXECUTE login_log_username_statement;
DEALLOCATE PREPARE login_log_username_statement;
SET @has_login_log_action = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='action');
SET @ddl_login_log_action = IF(@has_login_log_action=0, 'ALTER TABLE login_logs ADD COLUMN action varchar(20) NULL', 'SELECT 1');
PREPARE login_log_action_statement FROM @ddl_login_log_action;
EXECUTE login_log_action_statement;
DEALLOCATE PREPARE login_log_action_statement;
SET @has_login_log_login_type = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='login_type');
SET @ddl_login_log_login_type = IF(@has_login_log_login_type=0, 'ALTER TABLE login_logs ADD COLUMN login_type tinyint NULL', 'SELECT 1');
PREPARE login_log_login_type_statement FROM @ddl_login_log_login_type;
EXECUTE login_log_login_type_statement;
DEALLOCATE PREPARE login_log_login_type_statement;
SET @has_login_log_login_status = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='login_status');
SET @ddl_login_log_login_status = IF(@has_login_log_login_status=0, 'ALTER TABLE login_logs ADD COLUMN login_status boolean NULL', 'SELECT 1');
PREPARE login_log_login_status_statement FROM @ddl_login_log_login_status;
EXECUTE login_log_login_status_statement;
DEALLOCATE PREPARE login_log_login_status_statement;
SET @has_login_log_fail_reason = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='fail_reason');
SET @ddl_login_log_fail_reason = IF(@has_login_log_fail_reason=0, 'ALTER TABLE login_logs ADD COLUMN fail_reason varchar(512) NULL', 'SELECT 1');
PREPARE login_log_fail_reason_statement FROM @ddl_login_log_fail_reason;
EXECUTE login_log_fail_reason_statement;
DEALLOCATE PREPARE login_log_fail_reason_statement;
SET @has_login_log_ip = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='ip');
SET @ddl_login_log_ip = IF(@has_login_log_ip=0, 'ALTER TABLE login_logs ADD COLUMN ip varchar(45) NULL', 'SELECT 1');
PREPARE login_log_ip_statement FROM @ddl_login_log_ip;
EXECUTE login_log_ip_statement;
DEALLOCATE PREPARE login_log_ip_statement;
SET @has_login_log_ip_location = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='ip_location');
SET @ddl_login_log_ip_location = IF(@has_login_log_ip_location=0, 'ALTER TABLE login_logs ADD COLUMN ip_location varchar(128) NULL', 'SELECT 1');
PREPARE login_log_ip_location_statement FROM @ddl_login_log_ip_location;
EXECUTE login_log_ip_location_statement;
DEALLOCATE PREPARE login_log_ip_location_statement;
SET @has_login_log_user_agent = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='user_agent');
SET @ddl_login_log_user_agent = IF(@has_login_log_user_agent=0, 'ALTER TABLE login_logs ADD COLUMN user_agent varchar(512) NULL', 'SELECT 1');
PREPARE login_log_user_agent_statement FROM @ddl_login_log_user_agent;
EXECUTE login_log_user_agent_statement;
DEALLOCATE PREPARE login_log_user_agent_statement;
SET @has_login_log_device_type = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='device_type');
SET @ddl_login_log_device_type = IF(@has_login_log_device_type=0, 'ALTER TABLE login_logs ADD COLUMN device_type varchar(32) NULL', 'SELECT 1');
PREPARE login_log_device_type_statement FROM @ddl_login_log_device_type;
EXECUTE login_log_device_type_statement;
DEALLOCATE PREPARE login_log_device_type_statement;
SET @has_login_log_device_id = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='device_id');
SET @ddl_login_log_device_id = IF(@has_login_log_device_id=0, 'ALTER TABLE login_logs ADD COLUMN device_id varchar(128) NULL', 'SELECT 1');
PREPARE login_log_device_id_statement FROM @ddl_login_log_device_id;
EXECUTE login_log_device_id_statement;
DEALLOCATE PREPARE login_log_device_id_statement;
SET @has_login_log_os = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='os');
SET @ddl_login_log_os = IF(@has_login_log_os=0, 'ALTER TABLE login_logs ADD COLUMN os varchar(64) NULL', 'SELECT 1');
PREPARE login_log_os_statement FROM @ddl_login_log_os;
EXECUTE login_log_os_statement;
DEALLOCATE PREPARE login_log_os_statement;
SET @has_login_log_browser = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='browser');
SET @ddl_login_log_browser = IF(@has_login_log_browser=0, 'ALTER TABLE login_logs ADD COLUMN browser varchar(64) NULL', 'SELECT 1');
PREPARE login_log_browser_statement FROM @ddl_login_log_browser;
EXECUTE login_log_browser_statement;
DEALLOCATE PREPARE login_log_browser_statement;
SET @has_login_log_app_version = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='app_version');
SET @ddl_login_log_app_version = IF(@has_login_log_app_version=0, 'ALTER TABLE login_logs ADD COLUMN app_version varchar(32) NULL', 'SELECT 1');
PREPARE login_log_app_version_statement FROM @ddl_login_log_app_version;
EXECUTE login_log_app_version_statement;
DEALLOCATE PREPARE login_log_app_version_statement;
SET @has_login_log_session_id = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='session_id');
SET @ddl_login_log_session_id = IF(@has_login_log_session_id=0, 'ALTER TABLE login_logs ADD COLUMN session_id varchar(512) NULL', 'SELECT 1');
PREPARE login_log_session_id_statement FROM @ddl_login_log_session_id;
EXECUTE login_log_session_id_statement;
DEALLOCATE PREPARE login_log_session_id_statement;
SET @has_login_log_created_at = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='created_at');
SET @ddl_login_log_created_at = IF(@has_login_log_created_at=0, 'ALTER TABLE login_logs ADD COLUMN created_at datetime(6) NULL', 'SELECT 1');
PREPARE login_log_created_at_statement FROM @ddl_login_log_created_at;
EXECUTE login_log_created_at_statement;
DEALLOCATE PREPARE login_log_created_at_statement;
SET @has_login_log_updated_at = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='login_logs' AND column_name='updated_at');
SET @ddl_login_log_updated_at = IF(@has_login_log_updated_at=0, 'ALTER TABLE login_logs ADD COLUMN updated_at datetime(6) NULL', 'SELECT 1');
PREPARE login_log_updated_at_statement FROM @ddl_login_log_updated_at;
EXECUTE login_log_updated_at_statement;
DEALLOCATE PREPARE login_log_updated_at_statement;
UPDATE login_logs
SET created_at=COALESCE(created_at, occurred_at), updated_at=COALESCE(updated_at, occurred_at),
    username=COALESCE(username, attempted_login, ''),
    user_id=COALESCE(user_id, actor_login),
    action=COALESCE(action, 'login'),
    login_type=COALESCE(login_type, 1),
    login_status=COALESCE(login_status, succeeded),
    fail_reason=COALESCE(fail_reason, error_code)
WHERE created_at IS NULL OR updated_at IS NULL OR username IS NULL OR user_id IS NULL
   OR action IS NULL OR login_type IS NULL OR login_status IS NULL OR fail_reason IS NULL;
SET @has_login_idx_user_created = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='login_logs' AND index_name='idx_user_id_created_at');
SET @ddl_login_idx_user_created = IF(@has_login_idx_user_created=0, 'CREATE INDEX idx_user_id_created_at ON login_logs(user_id,created_at)', 'SELECT 1');
PREPARE login_idx_user_created_statement FROM @ddl_login_idx_user_created;
EXECUTE login_idx_user_created_statement;
DEALLOCATE PREPARE login_idx_user_created_statement;
SET @has_login_idx_created = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='login_logs' AND index_name='idx_created_at');
SET @ddl_login_idx_created = IF(@has_login_idx_created=0, 'CREATE INDEX idx_created_at ON login_logs(created_at)', 'SELECT 1');
PREPARE login_idx_created_statement FROM @ddl_login_idx_created;
EXECUTE login_idx_created_statement;
DEALLOCATE PREPARE login_idx_created_statement;
SET @has_login_idx_ip = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='login_logs' AND index_name='idx_ip');
SET @ddl_login_idx_ip = IF(@has_login_idx_ip=0, 'CREATE INDEX idx_ip ON login_logs(ip)', 'SELECT 1');
PREPARE login_idx_ip_statement FROM @ddl_login_idx_ip;
EXECUTE login_idx_ip_statement;
DEALLOCATE PREPARE login_idx_ip_statement;
SET @has_login_idx_status = (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='login_logs' AND index_name='idx_login_status');
SET @ddl_login_idx_status = IF(@has_login_idx_status=0, 'CREATE INDEX idx_login_status ON login_logs(login_status)', 'SELECT 1');
PREPARE login_idx_status_statement FROM @ddl_login_idx_status;
EXECUTE login_idx_status_statement;
DEALLOCATE PREPARE login_idx_status_statement;
CREATE TABLE IF NOT EXISTS behavior_events (
 id bigint primary key auto_increment, actor_login varchar(64), event_name varchar(48) not null,
 succeeded boolean not null, error_code varchar(32), duration_ms bigint not null,
 request_id char(36) not null, properties json not null, occurred_at datetime(6) not null,
 index by_time(occurred_at,id), index by_event(event_name,occurred_at),
 index by_actor(actor_login,occurred_at)
);
