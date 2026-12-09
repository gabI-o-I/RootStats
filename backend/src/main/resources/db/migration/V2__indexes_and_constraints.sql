CREATE INDEX ix_games_completed_date
    ON games (played_on DESC, id DESC) WHERE status = 'COMPLETED';
CREATE INDEX ix_games_completed_map_date
    ON games (map_id, played_on DESC, id DESC) WHERE status = 'COMPLETED';
CREATE INDEX ix_games_map ON games (map_id);
CREATE INDEX ix_participants_player_game ON game_participants (player_id, game_id);
CREATE INDEX ix_participants_faction_game ON game_participants (faction_id, game_id);
CREATE INDEX ix_game_audit_game_time ON game_audit_events (game_id, occurred_at DESC);

-- Validación diferida del agregado: no publicar un juego sin 2–6 participantes y ganador.
CREATE FUNCTION validate_completed_game(p_game_id BIGINT) RETURNS VOID
LANGUAGE plpgsql AS $$
DECLARE
    n INTEGER;
    winners INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM games WHERE id = p_game_id AND status = 'COMPLETED') THEN
        RETURN;
    END IF;
    SELECT count(*), count(*) FILTER (WHERE victory_method IS NOT NULL)
      INTO n, winners
      FROM game_participants WHERE game_id = p_game_id;
    IF n NOT BETWEEN 2 AND 6 OR winners < 1 THEN
        RAISE EXCEPTION 'Invalid completed game %: participants %, winners %', p_game_id, n, winners
            USING ERRCODE = '23514';
    END IF;
    IF EXISTS (SELECT 1 FROM game_participants WHERE game_id = p_game_id AND seat_order > n) THEN
        RAISE EXCEPTION 'Seat order outside participant range' USING ERRCODE = '23514';
    END IF;
    IF EXISTS (
        SELECT 1 FROM game_participants p JOIN game_participants ally
          ON ally.game_id = p.game_id AND ally.player_id = p.coalition_partner_player_id
        WHERE p.game_id = p_game_id AND
            ((p.victory_method IS NOT NULL) <> (ally.victory_method IS NOT NULL)
             OR ally.coalition_partner_player_id IS NOT NULL
             OR ally.score_status = 'NOT_TRACKED'
             OR ally.victory_method = 'DOMINANCE')
    ) THEN
        RAISE EXCEPTION 'Inconsistent coalition result' USING ERRCODE = '23514';
    END IF;
END;
$$;

CREATE FUNCTION check_game_row() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    PERFORM validate_completed_game(NEW.id);
    RETURN NULL;
END;
$$;

CREATE FUNCTION check_participant_row() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        PERFORM validate_completed_game(OLD.game_id);
    ELSIF TG_OP = 'UPDATE' THEN
        PERFORM validate_completed_game(NEW.game_id);
        IF OLD.game_id <> NEW.game_id THEN
            PERFORM validate_completed_game(OLD.game_id);
        END IF;
    ELSE
        PERFORM validate_completed_game(NEW.game_id);
    END IF;
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER ct_game_completed
AFTER INSERT OR UPDATE ON games
DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_game_row();

CREATE CONSTRAINT TRIGGER ct_participants_completed
AFTER INSERT OR UPDATE OR DELETE ON game_participants
DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_participant_row();
