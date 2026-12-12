BEGIN;

DO $$
BEGIN
    IF current_database() <> 'rootstats_benchmark' THEN
        RAISE EXCEPTION 'Ejecuta la carga únicamente en la base aislada rootstats_benchmark';
    END IF;
END;
$$;

INSERT INTO admin_users (username, password_hash, active)
VALUES ('benchmark', 'fixture', false);

INSERT INTO players (display_name)
SELECT 'Benchmark ' || lpad(n::text, 3, '0') FROM generate_series(1, 120) AS n;

WITH inserted_games AS (
    INSERT INTO games (played_on, map_id, duration_minutes, setup_type, created_by, updated_by)
    SELECT DATE '2024-01-01' + (n % 365), map.id, 60 + (n % 60), 'STANDARD', admin.id, admin.id
    FROM generate_series(1, 10000) AS n
    CROSS JOIN (SELECT id FROM game_maps WHERE code = 'AUTUMN') AS map
    CROSS JOIN (SELECT id FROM admin_users WHERE username = 'benchmark') AS admin
    RETURNING id
)
INSERT INTO game_participants (game_id, player_id, faction_id, seat_order, score_status, final_score, victory_method)
SELECT game.id, player.id, faction.id, result.seat, 'TRACKED', result.score, result.victory
FROM inserted_games AS game
CROSS JOIN (VALUES (1, 'MARQUISE', 31, 'POINTS'), (2, 'EYRIE', 18, NULL),
                  (3, 'WOODLAND_ALLIANCE', 22, NULL), (4, 'VAGABOND', 24, NULL)) AS result(seat, code, score, victory)
JOIN factions AS faction ON faction.code = result.code
JOIN players AS player ON player.display_name = 'Benchmark ' || lpad(((game.id + result.seat * 29) % 120 + 1)::text, 3, '0');

COMMIT;

ANALYZE;
