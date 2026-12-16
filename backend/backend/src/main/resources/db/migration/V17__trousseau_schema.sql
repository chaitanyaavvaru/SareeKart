-- Phase 11: Trousseau Board & Ceremony Lifecycle Schema

CREATE TABLE trousseau_boards (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       BIGINT NOT NULL,
    title         VARCHAR(200) NOT NULL,
    wedding_date  DATE,
    budget_limit  DECIMAL(12,2),
    status        ENUM('ACTIVE','ARCHIVED') NOT NULL DEFAULT 'ACTIVE',
    created_at    DATETIME NOT NULL,
    updated_at    DATETIME NOT NULL,
    CONSTRAINT fk_tb_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE trousseau_ceremonies (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    board_id       BIGINT NOT NULL,
    name           VARCHAR(100) NOT NULL,
    ceremony_type  ENUM('ENGAGEMENT','HALDI','MEHNDI','WEDDING','RECEPTION','OTHER') NOT NULL DEFAULT 'OTHER',
    ceremony_date  DATE,
    notes          TEXT,
    created_at     DATETIME NOT NULL,
    updated_at     DATETIME NOT NULL,
    CONSTRAINT fk_tc_board FOREIGN KEY (board_id) REFERENCES trousseau_boards(id) ON DELETE CASCADE
);

CREATE TABLE trousseau_items (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    ceremony_id  BIGINT NOT NULL,
    product_id   BIGINT NOT NULL,
    quantity     INT NOT NULL DEFAULT 1,
    notes        TEXT,
    created_at   DATETIME NOT NULL,
    updated_at   DATETIME NOT NULL,
    CONSTRAINT fk_ti_ceremony FOREIGN KEY (ceremony_id) REFERENCES trousseau_ceremonies(id) ON DELETE CASCADE,
    CONSTRAINT fk_ti_product  FOREIGN KEY (product_id)  REFERENCES products(id),
    CONSTRAINT uq_ti          UNIQUE (ceremony_id, product_id)
);

CREATE TABLE trousseau_collaborators (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    board_id         BIGINT NOT NULL,
    name             VARCHAR(150) NOT NULL,
    phone            VARCHAR(20),
    email            VARCHAR(255),
    status           ENUM('PENDING','ACTIVE','REVOKED') NOT NULL DEFAULT 'PENDING',
    share_token      VARCHAR(64) UNIQUE,
    token_expires_at DATETIME,
    created_at       DATETIME NOT NULL,
    updated_at       DATETIME NOT NULL,
    CONSTRAINT fk_tcol_board FOREIGN KEY (board_id) REFERENCES trousseau_boards(id) ON DELETE CASCADE
);

CREATE TABLE trousseau_votes (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    item_id         BIGINT NOT NULL,
    collaborator_id BIGINT NOT NULL,
    reaction        ENUM('LOVE','LIKE','SKIP') NOT NULL,
    note            TEXT,
    created_at      DATETIME NOT NULL,
    updated_at      DATETIME NOT NULL,
    CONSTRAINT fk_tv_item    FOREIGN KEY (item_id)         REFERENCES trousseau_items(id) ON DELETE CASCADE,
    CONSTRAINT fk_tv_collab  FOREIGN KEY (collaborator_id) REFERENCES trousseau_collaborators(id) ON DELETE CASCADE,
    CONSTRAINT uq_tv         UNIQUE (item_id, collaborator_id)
);

CREATE INDEX idx_tb_user       ON trousseau_boards(user_id);
CREATE INDEX idx_tc_board      ON trousseau_ceremonies(board_id);
CREATE INDEX idx_ti_ceremony   ON trousseau_items(ceremony_id);
CREATE INDEX idx_tcol_board    ON trousseau_collaborators(board_id);
CREATE INDEX idx_tcol_token    ON trousseau_collaborators(share_token);
CREATE INDEX idx_tv_item       ON trousseau_votes(item_id);
