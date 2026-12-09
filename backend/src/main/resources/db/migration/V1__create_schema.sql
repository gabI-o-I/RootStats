CREATE TABLE admin_users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username VARCHAR(80) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'ADMIN' CHECK (role IN ('ADMIN')),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (length(btrim(username)) > 0 AND username = btrim(username))
);
CREATE UNIQUE INDEX uq_admin_users_username_ci ON admin_users (lower(username));

CREATE TABLE players (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    display_name VARCHAR(80) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (length(btrim(display_name)) > 0 AND display_name = btrim(display_name))
);
CREATE UNIQUE INDEX uq_players_display_name_ci ON players (lower(display_name));

CREATE TABLE factions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE CHECK (code ~ '^[A-Z][A-Z0-9_]*$'),
    name VARCHAR(100) NOT NULL,
    color_hex CHAR(7) NOT NULL CHECK (color_hex ~ '^#[0-9A-Fa-f]{6}$'),
    max_copies_per_game SMALLINT NOT NULL DEFAULT 1
        CHECK (max_copies_per_game BETWEEN 1 AND 6),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (length(btrim(name)) > 0 AND name = btrim(name))
);
CREATE UNIQUE INDEX uq_factions_name_ci ON factions (lower(name));

CREATE TABLE game_maps (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE CHECK (code ~ '^[A-Z][A-Z0-9_]*$'),
    name VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (length(btrim(name)) > 0 AND name = btrim(name))
);
CREATE UNIQUE INDEX uq_game_maps_name_ci ON game_maps (lower(name));

CREATE TABLE games (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    played_on DATE NOT NULL,
    map_id BIGINT NOT NULL REFERENCES game_maps(id) ON DELETE RESTRICT,
    setup_type VARCHAR(20) NOT NULL CHECK (setup_type IN ('STANDARD','ADVANCED','CUSTOM')),
    duration_minutes INTEGER CHECK (duration_minutes > 0),
    notes TEXT CHECK (char_length(notes) <= 3000),
    status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED'
        CHECK (status IN ('COMPLETED','VOIDED')),
    version BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0),
    created_by BIGINT NOT NULL REFERENCES admin_users(id) ON DELETE RESTRICT,
    updated_by BIGINT NOT NULL REFERENCES admin_users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    voided_at TIMESTAMPTZ,
    voided_by BIGINT REFERENCES admin_users(id) ON DELETE RESTRICT,
    void_reason VARCHAR(500),
    CONSTRAINT ck_games_void_metadata CHECK (
        (status = 'COMPLETED' AND voided_at IS NULL AND voided_by IS NULL AND void_reason IS NULL)
        OR
        (status = 'VOIDED' AND voided_at IS NOT NULL AND voided_by IS NOT NULL
         AND void_reason IS NOT NULL AND length(btrim(void_reason)) > 0)
    )
);

CREATE TABLE game_participants (
    game_id BIGINT NOT NULL REFERENCES games(id) ON DELETE RESTRICT,
    player_id BIGINT NOT NULL REFERENCES players(id) ON DELETE RESTRICT,
    faction_id BIGINT NOT NULL REFERENCES factions(id) ON DELETE RESTRICT,
    seat_order SMALLINT CHECK (seat_order BETWEEN 1 AND 6),
    score_status VARCHAR(20) NOT NULL CHECK (score_status IN ('TRACKED','NOT_TRACKED','UNKNOWN')),
    final_score INTEGER,
    victory_method VARCHAR(20) CHECK (victory_method IN ('POINTS','DOMINANCE','COALITION')),
    coalition_partner_player_id BIGINT,
    PRIMARY KEY (game_id, player_id),
    CONSTRAINT uq_game_seat UNIQUE (game_id, seat_order) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT uq_game_coalition_partner UNIQUE (game_id, coalition_partner_player_id)
        DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT fk_coalition_partner FOREIGN KEY (game_id, coalition_partner_player_id)
        REFERENCES game_participants(game_id, player_id)
        DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT ck_score_consistency CHECK (
        (score_status = 'TRACKED' AND final_score IS NOT NULL AND final_score >= 0)
        OR (score_status IN ('NOT_TRACKED','UNKNOWN') AND final_score IS NULL)
    ),
    CONSTRAINT ck_no_self_coalition CHECK (
        coalition_partner_player_id IS NULL OR coalition_partner_player_id <> player_id
    ),
    CONSTRAINT ck_points_win CHECK (
        victory_method IS DISTINCT FROM 'POINTS'
        OR (score_status = 'TRACKED' AND final_score IS NOT NULL AND final_score >= 30)
    ),
    CONSTRAINT ck_dominance_score CHECK (
        victory_method IS DISTINCT FROM 'DOMINANCE' OR score_status = 'NOT_TRACKED'
    ),
    CONSTRAINT ck_coalition_win CHECK (
        victory_method IS DISTINCT FROM 'COALITION' OR coalition_partner_player_id IS NOT NULL
    ),
    CONSTRAINT ck_coalition_participant CHECK (
        coalition_partner_player_id IS NULL
        OR (score_status = 'NOT_TRACKED'
            AND (victory_method IS NULL OR victory_method = 'COALITION'))
    )
);

CREATE TABLE game_audit_events (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    game_id BIGINT NOT NULL REFERENCES games(id) ON DELETE RESTRICT,
    actor_id BIGINT NOT NULL REFERENCES admin_users(id) ON DELETE RESTRICT,
    event_type VARCHAR(20) NOT NULL CHECK (event_type IN ('CREATED','UPDATED','VOIDED')),
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    before_state JSONB,
    after_state JSONB NOT NULL,
    reason VARCHAR(500),
    CHECK ((event_type = 'CREATED' AND before_state IS NULL)
        OR (event_type IN ('UPDATED','VOIDED') AND before_state IS NOT NULL)),
    CHECK (event_type <> 'VOIDED' OR (reason IS NOT NULL AND length(btrim(reason)) > 0))
);
