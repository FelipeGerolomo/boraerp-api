-- V2: Persistent JWT/session token metadata

create table if not exists user_tokens (
  id uuid primary key default uuidv7(),
  user_id uuid not null references users(id) on delete cascade,
  company_id uuid references companies(id) on delete cascade,
  token_hash varchar(255) not null,
  token_type varchar(50) not null,
  session_id uuid not null,
  issued_at timestamptz not null,
  expires_at timestamptz not null,
  revoked_at timestamptz,
  last_used_at timestamptz,
  ip_address varchar(100),
  user_agent varchar(500),
  created_at timestamptz not null default now()
);

create unique index if not exists user_tokens_token_hash_uq_idx
  on user_tokens (token_hash);

create index if not exists user_tokens_user_id_idx
  on user_tokens (user_id);

create index if not exists user_tokens_company_id_idx
  on user_tokens (company_id);

create index if not exists user_tokens_session_id_idx
  on user_tokens (session_id);

create index if not exists user_tokens_expires_at_idx
  on user_tokens (expires_at);

create index if not exists user_tokens_revoked_at_idx
  on user_tokens (revoked_at);
