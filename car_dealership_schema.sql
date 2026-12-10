-- ====================================================================
-- AUTO PULSE DEALERSHIP — COMPLETE DATABASE SCHEMA
-- Includes: Per-Car Inventory, Saved Builds, Specs, and TCL Procedures
-- ====================================================================

CREATE DATABASE IF NOT EXISTS car_dealership;
USE car_dealership;

DROP VIEW IF EXISTS vw_customer_stats;
DROP VIEW IF EXISTS vw_3d_studio_cars;
DROP VIEW IF EXISTS vw_sales_ledger;
DROP VIEW IF EXISTS vw_live_inventory;
DROP VIEW IF EXISTS vw_car_accessory_inventory;
DROP PROCEDURE IF EXISTS sp_process_sale_with_savepoint;
DROP PROCEDURE IF EXISTS sp_upgrade_schema;

CREATE TABLE IF NOT EXISTS admins (
    admin_id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS makes (
    make_id INT AUTO_INCREMENT PRIMARY KEY,
    make_name VARCHAR(50) NOT NULL UNIQUE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS colors (
    color_id INT AUTO_INCREMENT PRIMARY KEY,
    color_name VARCHAR(30) NOT NULL UNIQUE,
    hex_code VARCHAR(7) NOT NULL DEFAULT '#FFFFFF',
    finish_type VARCHAR(30) DEFAULT 'Metallic',
    search_keyword VARCHAR(60) NOT NULL DEFAULT 'exterior'
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS accessories (
    accessory_id INT AUTO_INCREMENT PRIMARY KEY,
    accessory_name VARCHAR(100) NOT NULL UNIQUE,
    price DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    category VARCHAR(40) NOT NULL DEFAULT 'Exterior_3D',
    part_slot VARCHAR(40) NOT NULL DEFAULT 'spoiler',
    style_variant VARCHAR(40) DEFAULT 'custom',
    search_keyword VARCHAR(100) NOT NULL DEFAULT 'custom modified'
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS models (
    model_id INT AUTO_INCREMENT PRIMARY KEY,
    make_id INT NOT NULL,
    model_name VARCHAR(100) NOT NULL,
    FOREIGN KEY (make_id) REFERENCES makes(make_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS cars (
    car_id INT AUTO_INCREMENT PRIMARY KEY,
    model_id INT NOT NULL,
    manufacture_year YEAR NOT NULL,
    engine_capacity_cc INT,
    transmission VARCHAR(30) NOT NULL,
    fuel_type VARCHAR(30) NOT NULL,
    horsepower INT,
    torque_nm INT DEFAULT 0,
    drivetrain VARCHAR(30) DEFAULT 'FWD',
    acceleration_0_60 DECIMAL(4, 2) DEFAULT 0.00,
    top_speed_mph INT DEFAULT 0,
    features_json TEXT DEFAULT NULL,
    body_style VARCHAR(30) NOT NULL DEFAULT 'Sedan',
    base_msrp DECIMAL(10, 2) NOT NULL DEFAULT 28000.00,
    image_url VARCHAR(500) NOT NULL,
    FOREIGN KEY (model_id) REFERENCES models(model_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS car_look_images (
    look_id INT AUTO_INCREMENT PRIMARY KEY,
    car_id INT NOT NULL,
    search_signature VARCHAR(255) NOT NULL,
    image_url VARCHAR(500) NOT NULL,
    caption VARCHAR(255) DEFAULT NULL,
    INDEX idx_car_sig (car_id, search_signature),
    FOREIGN KEY (car_id) REFERENCES cars(car_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS car_colors (
    car_id INT NOT NULL,
    color_id INT NOT NULL,
    PRIMARY KEY (car_id, color_id),
    FOREIGN KEY (car_id) REFERENCES cars(car_id) ON DELETE CASCADE,
    FOREIGN KEY (color_id) REFERENCES colors(color_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS car_accessories (
    car_id INT NOT NULL,
    accessory_id INT NOT NULL,
    stock_quantity INT NOT NULL DEFAULT 50,
    sold_quantity INT NOT NULL DEFAULT 0,
    PRIMARY KEY (car_id, accessory_id),
    FOREIGN KEY (car_id) REFERENCES cars(car_id) ON DELETE CASCADE,
    FOREIGN KEY (accessory_id) REFERENCES accessories(accessory_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS inventory (
    vin VARCHAR(17) PRIMARY KEY,
    car_id INT NOT NULL,
    color_id INT NOT NULL,
    base_price DECIMAL(10, 2) NOT NULL,
    status VARCHAR(30) DEFAULT 'Available',
    arrival_date DATE,
    FOREIGN KEY (car_id) REFERENCES cars(car_id),
    FOREIGN KEY (color_id) REFERENCES colors(color_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS customers (
    customer_id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    first_name VARCHAR(50) NOT NULL,
    last_name VARCHAR(50) NOT NULL,
    email VARCHAR(100) UNIQUE,
    phone VARCHAR(20),
    address TEXT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS saved_builds (
    build_id INT AUTO_INCREMENT PRIMARY KEY,
    customer_id INT NOT NULL,
    car_id INT NOT NULL,
    paint_color_id INT DEFAULT NULL,
    accessories_json TEXT DEFAULT NULL,
    saved_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES customers(customer_id) ON DELETE CASCADE,
    FOREIGN KEY (car_id) REFERENCES cars(car_id) ON DELETE CASCADE,
    FOREIGN KEY (paint_color_id) REFERENCES colors(color_id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS sales (
    sale_id INT AUTO_INCREMENT PRIMARY KEY,
    vin VARCHAR(17) NOT NULL UNIQUE,
    customer_id INT NOT NULL,
    sale_date DATE NOT NULL,
    final_price DECIMAL(10, 2) NOT NULL,
    financing_method VARCHAR(30) NOT NULL,
    payment_plan_type VARCHAR(30) NOT NULL DEFAULT 'Paid in Full',
    total_installments INT NOT NULL DEFAULT 1,
    installments_paid INT NOT NULL DEFAULT 1,
    monthly_installment_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    amount_paid DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    remaining_balance DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    next_installment_date DATE DEFAULT NULL,
    custom_build_summary TEXT DEFAULT NULL,
    selected_photo_url VARCHAR(500) DEFAULT NULL,
    FOREIGN KEY (vin) REFERENCES inventory(vin),
    FOREIGN KEY (customer_id) REFERENCES customers(customer_id)
) ENGINE=InnoDB;

-- ====================================================================
-- INJECT MISSING PER-CAR ACCESSORY STOCK COLUMNS
-- ====================================================================
DELIMITER //
CREATE PROCEDURE sp_upgrade_schema()
BEGIN
    DECLARE CONTINUE HANDLER FOR 1060 BEGIN END; 
    ALTER TABLE car_accessories ADD COLUMN stock_quantity INT NOT NULL DEFAULT 50;
    ALTER TABLE car_accessories ADD COLUMN sold_quantity INT NOT NULL DEFAULT 0;
END //
DELIMITER ;
CALL sp_upgrade_schema();
DROP PROCEDURE sp_upgrade_schema;

-- ====================================================================
-- VIEWS
-- ====================================================================
CREATE OR REPLACE VIEW vw_live_inventory AS
SELECT 
    i.vin, i.car_id, ma.make_name, mo.model_name, c.manufacture_year,
    c.body_style, c.engine_capacity_cc, c.transmission, c.fuel_type, c.horsepower, c.torque_nm,
    c.drivetrain, c.acceleration_0_60, c.top_speed_mph, c.features_json,
    c.image_url, col.color_name, col.hex_code, i.base_price, i.status, i.arrival_date,
    COALESCE(DATEDIFF(CURRENT_DATE, i.arrival_date), 0) AS days_on_lot,
    CONCAT(cu.first_name, ' ', cu.last_name) AS buyer_name, cu.username AS buyer_username,
    s.payment_plan_type, s.next_installment_date
FROM inventory i
JOIN cars c ON i.car_id = c.car_id
JOIN models mo ON c.model_id = mo.model_id
JOIN makes ma ON mo.make_id = ma.make_id
JOIN colors col ON i.color_id = col.color_id
LEFT JOIN sales s ON i.vin = s.vin
LEFT JOIN customers cu ON s.customer_id = cu.customer_id;

CREATE OR REPLACE VIEW vw_3d_studio_cars AS
SELECT 
    c.car_id, CONCAT(c.manufacture_year, ' ', ma.make_name, ' ', mo.model_name) AS display_name,
    ma.make_name, mo.model_name, c.manufacture_year, c.body_style,
    c.horsepower, c.torque_nm, c.engine_capacity_cc, c.fuel_type, c.transmission, 
    c.drivetrain, c.acceleration_0_60, c.top_speed_mph, c.features_json,
    c.base_msrp, c.image_url,
    (SELECT COUNT(*) FROM inventory inv WHERE inv.car_id = c.car_id AND inv.status = 'Available') AS available_units
FROM cars c
JOIN models mo ON c.model_id = mo.model_id
JOIN makes ma ON mo.make_id = ma.make_id
ORDER BY c.car_id;

CREATE OR REPLACE VIEW vw_sales_ledger AS
SELECT 
    s.sale_id, s.sale_date, s.vin, cu.customer_id, cu.username AS customer_username,
    CONCAT(cu.first_name, ' ', cu.last_name) AS customer_name,
    cu.email AS customer_email, cu.phone AS customer_phone, c.car_id,
    CONCAT(c.manufacture_year, ' ', ma.make_name, ' ', mo.model_name) AS vehicle_title,
    c.body_style, col.color_name, col.hex_code, i.base_price, s.final_price,
    (s.final_price - i.base_price) AS profit_margin, s.financing_method,
    s.payment_plan_type, s.total_installments, s.installments_paid,
    s.monthly_installment_amount, s.amount_paid, s.remaining_balance, s.next_installment_date,
    DATEDIFF(s.next_installment_date, CURRENT_DATE) AS days_until_due,
    COALESCE(s.custom_build_summary, 'Factory Stock Configuration') AS custom_build_summary,
    COALESCE(s.selected_photo_url, c.image_url) AS selected_photo_url
FROM sales s
JOIN customers cu ON s.customer_id = cu.customer_id
JOIN inventory i ON s.vin = i.vin
JOIN cars c ON i.car_id = c.car_id
JOIN models mo ON c.model_id = mo.model_id
JOIN makes ma ON mo.make_id = ma.make_id
JOIN colors col ON i.color_id = col.color_id;

CREATE OR REPLACE VIEW vw_car_accessory_inventory AS
SELECT 
    c.car_id,
    CONCAT(c.manufacture_year, ' ', ma.make_name, ' ', mo.model_name) AS car_name,
    a.accessory_id,
    a.accessory_name,
    a.part_slot,
    a.price,
    ca.stock_quantity,
    ca.sold_quantity
FROM car_accessories ca
JOIN cars c ON ca.car_id = c.car_id
JOIN models mo ON c.model_id = mo.model_id
JOIN makes ma ON mo.make_id = ma.make_id
JOIN accessories a ON ca.accessory_id = a.accessory_id
ORDER BY c.car_id, a.part_slot, a.accessory_name;

-- ====================================================================
-- STORED PROCEDURE WITH SAVEPOINT & ROLLBACK
-- ====================================================================
DELIMITER //
CREATE PROCEDURE sp_process_sale_with_savepoint(
    IN p_vin VARCHAR(17),
    IN p_customer_id INT,
    IN p_final_price DECIMAL(10, 2),
    IN p_financing_method VARCHAR(30),
    IN p_plan_type VARCHAR(30),
    IN p_total_inst INT,
    IN p_paid_inst INT,
    IN p_monthly_amt DECIMAL(10, 2),
    IN p_amt_paid DECIMAL(10, 2),
    IN p_rem_bal DECIMAL(10, 2),
    IN p_next_due DATE,
    IN p_custom_summary TEXT,
    IN p_photo_url VARCHAR(500)
)
BEGIN
    DECLARE v_status VARCHAR(20);
    
    START TRANSACTION;
    SELECT status INTO v_status FROM inventory WHERE vin = p_vin FOR UPDATE;

    IF v_status IN ('Available', 'Reserved') THEN
        UPDATE inventory SET status = 'Sold' WHERE vin = p_vin;
        SAVEPOINT inventory_secured;
        
        BEGIN
            DECLARE EXIT HANDLER FOR SQLEXCEPTION 
            BEGIN
                ROLLBACK TO SAVEPOINT inventory_secured;
                ROLLBACK;
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Transaction failed. Rolled back to savepoint.';
            END;

            INSERT INTO sales (
                vin, customer_id, sale_date, final_price, 
                financing_method, payment_plan_type, total_installments, 
                installments_paid, monthly_installment_amount, amount_paid, 
                remaining_balance, next_installment_date,
                custom_build_summary, selected_photo_url
            ) VALUES (
                p_vin, p_customer_id, CURRENT_DATE, p_final_price, 
                p_financing_method, p_plan_type, p_total_inst, p_paid_inst, 
                p_monthly_amt, p_amt_paid, p_rem_bal, p_next_due,
                p_custom_summary, p_photo_url
            );
            COMMIT;
        END;
    ELSE
        ROLLBACK;
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Vehicle is not available for sale.';
    END IF;
END //
DELIMITER ;