-- V1: Initial user/company access structure

-- Reusable trigger function for updated_at columns
create or replace function set_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

-- ------------------------------------------------------------
-- user_statuses (lookup)
-- ------------------------------------------------------------
create table if not exists user_statuses (
  id smallint primary key,
  code varchar(50) not null unique,
  name varchar(100) not null,
  description varchar(255),
  created_at timestamptz not null default now()
);

insert into user_statuses (id, code, name, description)
values
  (1, 'ACTIVE', 'Active', 'User account is active'),
  (2, 'INACTIVE', 'Inactive', 'User account is inactive'),
  (3, 'PENDING_VERIFICATION', 'Pending Verification', 'User account is awaiting verification'),
  (4, 'BLOCKED', 'Blocked', 'User account is blocked')
on conflict do nothing;

-- ------------------------------------------------------------
-- company_statuses (lookup)
-- ------------------------------------------------------------
create table if not exists company_statuses (
  id smallint primary key,
  code varchar(50) not null unique,
  name varchar(100) not null,
  description varchar(255),
  created_at timestamptz not null default now()
);

insert into company_statuses (id, code, name, description)
values
  (1, 'ACTIVE', 'Active', 'Company is active'),
  (2, 'INACTIVE', 'Inactive', 'Company is inactive'),
  (3, 'PENDING_VERIFICATION', 'Pending Verification', 'Company is awaiting verification'),
  (4, 'SUSPENDED', 'Suspended', 'Company is suspended')
on conflict do nothing;

-- ------------------------------------------------------------
-- company_member_roles (lookup)
-- ------------------------------------------------------------
create table if not exists company_member_roles (
  id smallint primary key,
  code varchar(50) not null unique,
  name varchar(100) not null,
  description varchar(255),
  created_at timestamptz not null default now()
);

insert into company_member_roles (id, code, name, description)
values
  (1, 'OWNER', 'Owner', 'Primary owner of the company workspace'),
  (2, 'ADMIN', 'Admin', 'Administrator with elevated permissions'),
  (3, 'MEMBER', 'Member', 'Regular company member'),
  (4, 'ACCOUNTANT', 'Accountant', 'Accountant role for financial operations')
on conflict do nothing;

-- ------------------------------------------------------------
-- company_member_statuses (lookup)
-- ------------------------------------------------------------
create table if not exists company_member_statuses (
  id smallint primary key,
  code varchar(50) not null unique,
  name varchar(100) not null,
  description varchar(255),
  created_at timestamptz not null default now()
);

insert into company_member_statuses (id, code, name, description)
values
  (1, 'ACTIVE', 'Active', 'Membership is active'),
  (2, 'INACTIVE', 'Inactive', 'Membership is inactive'),
  (3, 'INVITED', 'Invited', 'Membership invitation is pending'),
  (4, 'REMOVED', 'Removed', 'Membership was removed')
on conflict do nothing;

-- ------------------------------------------------------------
-- users
-- ------------------------------------------------------------
create table if not exists users (
  id uuid primary key default uuidv7(),
  first_name varchar(120) not null,
  last_name varchar(120) not null,
  email varchar(255) not null,
  phone varchar(30),
  password_hash varchar(255) not null,
  status_id smallint not null references user_statuses(id),
  email_verified_at timestamptz,
  phone_verified_at timestamptz,
  last_login_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create unique index if not exists users_email_lower_uq
  on users (lower(email));

create index if not exists users_status_id_idx
  on users (status_id);

create index if not exists users_created_at_idx
  on users (created_at);

-- ------------------------------------------------------------
-- companies
-- ------------------------------------------------------------
create table if not exists companies (
  id uuid primary key default uuidv7(),
  legal_name varchar(180) not null,
  trade_name varchar(180),
  cnpj varchar(14) not null,
  phone varchar(30),
  email varchar(255),
  status_id smallint not null references company_statuses(id),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint companies_cnpj_unique unique (cnpj),
  constraint companies_cnpj_format_chk check (cnpj ~ '^[0-9]{14}$')
);

create index if not exists companies_status_id_idx
  on companies (status_id);

create index if not exists companies_created_at_idx
  on companies (created_at);

-- ------------------------------------------------------------
-- company_members
-- ------------------------------------------------------------
create table if not exists company_members (
  id uuid primary key default uuidv7(),
  company_id uuid not null references companies(id) on delete cascade,
  user_id uuid not null references users(id) on delete cascade,
  role_id smallint not null references company_member_roles(id),
  status_id smallint not null references company_member_statuses(id),
  invited_by_user_id uuid references users(id) on delete set null,
  joined_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint company_members_company_user_unique unique (company_id, user_id)
);

create index if not exists company_members_company_id_idx
  on company_members (company_id);

create index if not exists company_members_user_id_idx
  on company_members (user_id);

create index if not exists company_members_role_id_idx
  on company_members (role_id);

create index if not exists company_members_status_id_idx
  on company_members (status_id);

create index if not exists company_members_company_status_idx
  on company_members (company_id, status_id);

create index if not exists company_members_user_status_idx
  on company_members (user_id, status_id);

-- ------------------------------------------------------------
-- updated_at triggers
-- ------------------------------------------------------------
drop trigger if exists users_set_updated_at_tg on users;
create trigger users_set_updated_at_tg
before update on users
for each row
execute function set_updated_at();

drop trigger if exists companies_set_updated_at_tg on companies;
create trigger companies_set_updated_at_tg
before update on companies
for each row
execute function set_updated_at();

drop trigger if exists company_members_set_updated_at_tg on company_members;
create trigger company_members_set_updated_at_tg
before update on company_members
for each row
execute function set_updated_at();
