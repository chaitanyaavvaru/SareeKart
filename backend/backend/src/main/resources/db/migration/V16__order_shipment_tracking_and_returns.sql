-- V16: Post-Purchase Shipment Tracking & Customer Return Request Lifecycle
ALTER TABLE orders
  ADD COLUMN courier_name VARCHAR(100) NULL,
  ADD COLUMN tracking_number VARCHAR(100) NULL,
  ADD COLUMN tracking_url VARCHAR(500) NULL,
  ADD COLUMN return_status VARCHAR(30) NOT NULL DEFAULT 'NONE',
  ADD COLUMN return_reason VARCHAR(100) NULL,
  ADD COLUMN return_comment TEXT NULL,
  ADD COLUMN return_requested_at TIMESTAMP NULL,
  ADD COLUMN return_resolved_at TIMESTAMP NULL,
  ADD COLUMN return_admin_notes TEXT NULL;

CREATE INDEX idx_orders_return_status ON orders (return_status);
