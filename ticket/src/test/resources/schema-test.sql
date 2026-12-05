CREATE TABLE IF NOT EXISTS tickets (
                                       ticket_id CHAR(36) NOT NULL PRIMARY KEY,
                                       submitted_by CHAR(36) NOT NULL,
                                       assigned_to CHAR(36) NULL,
                                       title VARCHAR(200) NOT NULL,
                                       description TEXT NOT NULL,
                                       category VARCHAR(50) NOT NULL,
                                       status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
                                       created_at DATETIME(3) NOT NULL,
                                       updated_at DATETIME(3) NOT NULL,
                                       resolution TEXT NULL,
                                       resolved_at DATETIME(3) NULL,
                                       version BIGINT NOT NULL DEFAULT 0,

                                       INDEX idx_tickets_submitted_created (submitted_by, created_at),
                                       INDEX idx_tickets_assigned_status (assigned_to, status),

                                       CONSTRAINT ck_tickets_workflow CHECK (
                                           category IN ('NETWORK', 'ACCOUNT_ACCESS', 'HARDWARE', 'DEVELOPMENT_TOOLS', 'OTHER')
                                               AND version >= 0
                                               AND (
                                               (status = 'OPEN'
                                                   AND assigned_to IS NULL
                                                   AND resolution IS NULL
                                                   AND resolved_at IS NULL)
                                                   OR (status = 'IN_PROGRESS'
                                                   AND assigned_to IS NOT NULL
                                                   AND resolution IS NULL
                                                   AND resolved_at IS NULL)
                                                   OR (status = 'RESOLVED'
                                                   AND assigned_to IS NOT NULL
                                                   AND resolution IS NOT NULL
                                                   AND CHAR_LENGTH(TRIM(resolution)) > 0
                                                   AND resolved_at IS NOT NULL)
                                               )
                                           )
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS ticket_history (
                                              history_id CHAR(36) NOT NULL PRIMARY KEY,
                                              ticket_id CHAR(36) NOT NULL,
                                              performed_by CHAR(36) NOT NULL,
                                              occurred_at DATETIME(3) NOT NULL,
                                              previous_status VARCHAR(30) NULL,
                                              new_status VARCHAR(30) NOT NULL,

                                              CONSTRAINT fk_ticket_history_ticket
                                                  FOREIGN KEY (ticket_id) REFERENCES tickets (ticket_id)
                                                      ON DELETE CASCADE ON UPDATE RESTRICT,

                                              CONSTRAINT uk_ticket_history_status UNIQUE (ticket_id, new_status),

                                              INDEX idx_ticket_history_order (ticket_id, occurred_at, history_id),

                                              CONSTRAINT ck_ticket_history_transition CHECK (
                                                  (previous_status IS NULL AND new_status = 'OPEN')
                                                      OR (previous_status IS NOT NULL
                                                      AND previous_status = 'OPEN' AND new_status = 'IN_PROGRESS')
                                                      OR (previous_status IS NOT NULL
                                                      AND previous_status = 'IN_PROGRESS' AND new_status = 'RESOLVED')
                                                  )
) ENGINE = InnoDB;