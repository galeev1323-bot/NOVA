-- Persist every accepted move so completed NOVA chess games can be replayed.
create table if not exists public.chess_game_moves (
  id bigint generated always as identity primary key,
  game_id uuid not null references public.chess_games(id) on delete cascade,
  ply integer not null check (ply > 0),
  player_id uuid not null references auth.users(id) on delete cascade,
  move_uci text not null check (move_uci ~ '^[a-h][1-8][a-h][1-8][qrbn]?$'),
  fen_before text not null,
  fen_after text not null,
  created_at timestamptz not null default now(),
  unique (game_id, ply)
);
alter table public.chess_game_moves enable row level security;
drop policy if exists chess_moves_read_players on public.chess_game_moves;
create policy chess_moves_read_players on public.chess_game_moves
for select to authenticated using (
  exists (select 1 from public.chess_games g
          where g.id = game_id and auth.uid() in (g.white_player, g.black_player))
);
revoke all on public.chess_game_moves from anon, authenticated;
grant select on public.chess_game_moves to authenticated;

create or replace function public.submit_chess_move(
 p_game_id uuid,p_expected_fen text,p_new_fen text,p_move_uci text,p_result text default 'active'
) returns void language plpgsql security definer set search_path=public as $$
declare g public.chess_games%rowtype;
declare next_ply integer;
begin
 if auth.uid() is null then raise exception 'not_authenticated'; end if;
 if p_expected_fen is null or length(p_expected_fen)>120 or p_new_fen is null or length(p_new_fen)>120
 or p_move_uci !~ '^[a-h][1-8][a-h][1-8][qrbn]?$'
 or p_result not in ('active','white_won','black_won','draw') then raise exception 'invalid_move_payload'; end if;
 select * into g from public.chess_games where id=p_game_id for update;
 if not found or g.status<>'active' then raise exception 'game_not_active'; end if;
 if g.fen<>p_expected_fen then raise exception 'position_outdated'; end if;
 if (split_part(g.fen,' ',2)='w' and g.white_player<>auth.uid())
 or (split_part(g.fen,' ',2)='b' and g.black_player<>auth.uid()) then raise exception 'not_your_turn'; end if;
 if p_result='white_won' and split_part(p_new_fen,' ',2)<>'b'
 or p_result='black_won' and split_part(p_new_fen,' ',2)<>'w' then raise exception 'invalid_result_turn'; end if;
 select coalesce(max(ply),0)+1 into next_ply from public.chess_game_moves where game_id=p_game_id;
 insert into public.chess_game_moves(game_id,ply,player_id,move_uci,fen_before,fen_after)
 values(p_game_id,next_ply,auth.uid(),p_move_uci,p_expected_fen,p_new_fen);
 update public.chess_games set fen=p_new_fen,last_move=p_move_uci,status=p_result,updated_at=now() where id=p_game_id;
end; $$;
revoke all on function public.submit_chess_move(uuid,text,text,text,text) from public;
grant execute on function public.submit_chess_move(uuid,text,text,text,text) to authenticated;

create or replace function public.get_chess_game_moves(p_game_id uuid)
returns table(ply integer, player_id uuid, move_uci text, fen_before text, fen_after text, created_at timestamptz)
language plpgsql security definer set search_path=public as $$
begin
 if auth.uid() is null then raise exception 'not_authenticated'; end if;
 if not exists (select 1 from public.chess_games g
               where g.id=p_game_id and auth.uid() in (g.white_player,g.black_player)) then
   raise exception 'not_a_player';
 end if;
 return query select m.ply,m.player_id,m.move_uci,m.fen_before,m.fen_after,m.created_at
 from public.chess_game_moves m where m.game_id=p_game_id order by m.ply;
end; $$;
revoke all on function public.get_chess_game_moves(uuid) from public;
grant execute on function public.get_chess_game_moves(uuid) to authenticated;
