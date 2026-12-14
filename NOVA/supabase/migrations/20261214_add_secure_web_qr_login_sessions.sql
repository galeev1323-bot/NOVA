create table if not exists public.web_login_sessions (
  id uuid primary key,
  browser_secret_hash text not null,
  scan_secret_hash text not null,
  status text not null default 'pending'
    check (status in ('pending','approved','consumed','expired')),
  user_id uuid references auth.users(id) on delete cascade,
  magic_token_hash text,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null,
  approved_at timestamptz,
  completed_at timestamptz,
  constraint web_login_sessions_expiry_check check (expires_at > created_at),
  constraint web_login_sessions_state_check check (
    (status = 'pending' and user_id is null and magic_token_hash is null) or
    (status = 'approved' and user_id is not null and magic_token_hash is not null) or
    (status in ('consumed','expired') and magic_token_hash is null)
  )
);

create index if not exists web_login_sessions_expiry_idx
  on public.web_login_sessions (expires_at);

alter table public.web_login_sessions enable row level security;
revoke all on table public.web_login_sessions from public, anon, authenticated;
grant all on table public.web_login_sessions to service_role;
