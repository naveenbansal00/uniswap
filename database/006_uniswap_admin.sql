CREATE TABLE IF NOT EXISTS platform_settings (
  id INT NOT NULL PRIMARY KEY,
  headline VARCHAR(110) NOT NULL,
  description VARCHAR(300) NOT NULL,
  announcement VARCHAR(240) NOT NULL,
  require_listing_approval BIT NOT NULL
);

CREATE TABLE IF NOT EXISTS marketplace_reports (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  reporter_id BIGINT NOT NULL,
  target_type VARCHAR(16) NOT NULL,
  target_id BIGINT NOT NULL,
  reason VARCHAR(500) NOT NULL,
  filed_at DATETIME(6) NOT NULL,
  resolved_at DATETIME(6),
  resolution VARCHAR(500),
  CONSTRAINT fk_reporter FOREIGN KEY (reporter_id) REFERENCES users(id),
  CONSTRAINT uk_marketplace_report UNIQUE (reporter_id, target_type, target_id)
);
