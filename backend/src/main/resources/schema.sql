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
 id bigint primary key auto_increment, attempted_login varchar(64), actor_login varchar(64),
 channel varchar(16) not null, succeeded boolean not null, error_code varchar(32),
 duration_ms bigint not null, request_id char(36) not null, occurred_at datetime(6) not null,
 index by_time(occurred_at,id), index by_actor(actor_login,occurred_at)
);
CREATE TABLE IF NOT EXISTS behavior_events (
 id bigint primary key auto_increment, actor_login varchar(64), event_name varchar(48) not null,
 succeeded boolean not null, error_code varchar(32), duration_ms bigint not null,
 request_id char(36) not null, properties json not null, occurred_at datetime(6) not null,
 index by_time(occurred_at,id), index by_event(event_name,occurred_at),
 index by_actor(actor_login,occurred_at)
);
