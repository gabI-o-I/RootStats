BEGIN;

DO $$
DECLARE
    admin_id bigint;
    map_id bigint;
    first_faction bigint;
    second_faction bigint;
    winner_id bigint;
    other_id bigint;
    game_id bigint;
BEGIN
    SELECT id INTO STRICT map_id FROM game_maps WHERE code = 'AUTUMN';
    SELECT id INTO STRICT first_faction FROM factions WHERE code = 'MARQUISE';
    SELECT id INTO STRICT second_faction FROM factions WHERE code = 'EYRIE';

    INSERT INTO admin_users (username, password_hash)
    VALUES ('schema_test', 'fixture') RETURNING id INTO admin_id;
    INSERT INTO players (display_name)
    VALUES ('Schema Test Winner') RETURNING id INTO winner_id;
    INSERT INTO players (display_name)
    VALUES ('Schema Test Opponent') RETURNING id INTO other_id;

    BEGIN
        INSERT INTO players (display_name) VALUES ('SCHEMA TEST WINNER');
        RAISE EXCEPTION 'Se admitió un alias duplicado';
    EXCEPTION WHEN unique_violation THEN
        NULL;
    END;

    BEGIN
        INSERT INTO games (played_on, map_id, setup_type, created_by, updated_by)
        VALUES (CURRENT_DATE, -1, 'STANDARD', admin_id, admin_id);
        RAISE EXCEPTION 'Se admitió una partida con un mapa inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        NULL;
    END;

    BEGIN
        INSERT INTO games (played_on, map_id, setup_type, duration_minutes, created_by, updated_by)
        VALUES (CURRENT_DATE, map_id, 'STANDARD', 0, admin_id, admin_id);
        RAISE EXCEPTION 'Se admitió una duración de cero minutos';
    EXCEPTION WHEN check_violation THEN
        NULL;
    END;

    BEGIN
        INSERT INTO games (played_on, map_id, setup_type, created_by, updated_by)
        VALUES (CURRENT_DATE, map_id, 'STANDARD', admin_id, admin_id);
        SET CONSTRAINTS ct_game_completed IMMEDIATE;
        RAISE EXCEPTION 'Se admitió una partida completada sin participantes';
    EXCEPTION WHEN check_violation THEN
        NULL;
    END;

    INSERT INTO games (played_on, map_id, setup_type, created_by, updated_by)
    VALUES (CURRENT_DATE, map_id, 'STANDARD', admin_id, admin_id)
    RETURNING id INTO game_id;

    BEGIN
        INSERT INTO game_participants (game_id, player_id, faction_id, score_status, final_score, victory_method)
        VALUES (game_id, winner_id, first_faction, 'TRACKED', 29, 'POINTS');
        RAISE EXCEPTION 'Se admitió una victoria por puntos con menos de 30 PV';
    EXCEPTION WHEN check_violation THEN
        NULL;
    END;

    INSERT INTO game_participants
        (game_id, player_id, faction_id, seat_order, score_status, final_score, victory_method)
    VALUES
        (game_id, winner_id, first_faction, 1, 'TRACKED', 30, 'POINTS'),
        (game_id, other_id, second_faction, 2, 'TRACKED', 0, NULL);

    SET CONSTRAINTS ALL IMMEDIATE;
END;
$$;

ROLLBACK;
