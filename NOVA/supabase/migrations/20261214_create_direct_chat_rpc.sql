create or replace function public.create_direct_chat(p_username text)
returns uuid
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_me uuid := auth.uid();
  v_other uuid;
  v_chat uuid;
  v_username text := lower(regexp_replace(btrim(coalesce(p_username, '')), '^@', ''));
begin
  if v_me is null then
    raise exception 'Authentication required' using errcode = '42501';
  end if;
  if v_username !~ '^[a-z0-9_]{3,32}$' then
    raise exception 'Enter a valid NOVA username' using errcode = '22023';
  end if;

  select p.id into v_other
  from public.profiles p
  where lower(p.username) = v_username
  limit 1;

  if v_other is null then
    raise exception 'NOVA user not found' using errcode = 'P0002';
  end if;
  if v_other = v_me then
    raise exception 'You cannot start a chat with yourself' using errcode = '22023';
  end if;

  if exists (
    select 1 from public.blocks b
    where (b.blocker_id = v_me and b.blocked_id = v_other)
       or (b.blocker_id = v_other and b.blocked_id = v_me)
  ) then
    raise exception 'A chat cannot be created because of privacy settings' using errcode = '42501';
  end if;

  perform pg_advisory_xact_lock(
    hashtextextended(least(v_me::text, v_other::text) || ':' || greatest(v_me::text, v_other::text), 0)
  );

  select c.id into v_chat
  from public.chats c
  where c.is_group = false
    and exists (select 1 from public.chat_members m where m.chat_id = c.id and m.user_id = v_me)
    and exists (select 1 from public.chat_members m where m.chat_id = c.id and m.user_id = v_other)
    and (select count(*) from public.chat_members m where m.chat_id = c.id) = 2
  order by c.created_at desc
  limit 1;

  if v_chat is not null then
    return v_chat;
  end if;

  insert into public.chats (is_group, created_by)
  values (false, v_me)
  returning id into v_chat;

  insert into public.chat_members (chat_id, user_id, role)
  values (v_chat, v_me, 'member'), (v_chat, v_other, 'member');

  return v_chat;
end;
$$;

revoke all on function public.create_direct_chat(text) from public;
revoke all on function public.create_direct_chat(text) from anon;
grant execute on function public.create_direct_chat(text) to authenticated;