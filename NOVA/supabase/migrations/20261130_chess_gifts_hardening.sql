-- NOVA: harden chess RPC checks. Chess move legality still must be checked by the client chesslib;
-- this RPC adds authorization, turn and optimistic-position checks but does not implement a chess engine.
create or replace function public.accept_chess_game(p_game_id uuid)
returns void language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'not_authenticated'; end if;
  update public.chess_games set status='active', updated_at=now()
  where id=p_game_id and black_player=auth.uid() and status='pending';
  if not found then raise exception 'game_not_available'; end if;
end; $$;
revoke all on function public.accept_chess_game(uuid) from public;
grant execute on function public.accept_chess_game(uuid) to authenticated;

create or replace function public.submit_chess_move(
 p_game_id uuid,p_expected_fen text,p_new_fen text,p_move_uci text,p_result text default 'active'
) returns void language plpgsql security definer set search_path=public as $$
declare g public.chess_games%rowtype;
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
 update public.chess_games set fen=p_new_fen,last_move=p_move_uci,status=p_result,updated_at=now() where id=p_game_id;
end; $$;
revoke all on function public.submit_chess_move(uuid,text,text,text,text) from public;
grant execute on function public.submit_chess_move(uuid,text,text,text,text) to authenticated;

create or replace function public.resign_chess_game(p_game_id uuid)
returns void language plpgsql security definer set search_path=public as $$
declare g public.chess_games%rowtype;
begin
 if auth.uid() is null then raise exception 'not_authenticated'; end if;
 select * into g from public.chess_games where id=p_game_id for update;
 if not found or g.status<>'active' then raise exception 'game_not_active'; end if;
 if g.white_player=auth.uid() then update public.chess_games set status='black_won',updated_at=now() where id=p_game_id;
 elsif g.black_player=auth.uid() then update public.chess_games set status='white_won',updated_at=now() where id=p_game_id;
 else raise exception 'not_a_player'; end if;
end; $$;
revoke all on function public.resign_chess_game(uuid) from public;
grant execute on function public.resign_chess_game(uuid) to authenticated;
