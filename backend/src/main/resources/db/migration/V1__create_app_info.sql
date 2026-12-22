CREATE TABLE app_info (
    id            SERIAL PRIMARY KEY,
    app_name      VARCHAR(100) NOT NULL,
    app_version   VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO app_info (app_name, app_version)
VALUES ('SprintDesk', '0.0.1');