from flask import Flask, render_template_string, request, redirect, url_for, flash, jsonify, session
import mysql.connector
import mysql.connector.errors
from datetime import date, datetime, timedelta
from decimal import Decimal
import urllib.request
import urllib.parse
import ssl
import html as html_lib
import json
import re
import random
from functools import wraps

app = Flask(__name__)
app.secret_key = "autopulse_production_secret_key"
app.permanent_session_lifetime = timedelta(days=30)

# --- UPDATE YOUR LOCAL MYSQL CREDENTIALS HERE ---
DB_CONFIG = {
    "host": "localhost",
    "user": "root",
    "password": "Kjc#12345",          
    "database": "car_dealership"
}

SSL_CTX = ssl._create_unverified_context()
PHOTO_SEARCH_CACHE = {}

VERIFIED_CAR_IMAGES = {
    1:  "https://commons.wikimedia.org/wiki/Special:FilePath/Toyota_Camry_(XV70)_2.5_V_HEV_2022_(1).jpg?width=1200",
    2:  "https://commons.wikimedia.org/wiki/Special:FilePath/Honda_CIVIC_TYPE_R_(FL5)_front.jpg?width=1200",
    3:  "https://commons.wikimedia.org/wiki/Special:FilePath/2024_Ford_Mustang_5.0_GT_in_Race_Red,_front_left.jpg?width=1200",
    4:  "https://commons.wikimedia.org/wiki/Special:FilePath/BMW_M3_Competition_(G80)_IMG_4042.jpg?width=1200",
    5:  "https://commons.wikimedia.org/wiki/Special:FilePath/Porsche_992_Carrera_4S_IMG_2942.jpg?width=1200",
    6:  "https://commons.wikimedia.org/wiki/Special:FilePath/2023_Tesla_Model_S_Plaid.jpg?width=1200",
    7:  "https://commons.wikimedia.org/wiki/Special:FilePath/Nissan_GT-R_Nismo.jpg?width=1200",
    8:  "https://commons.wikimedia.org/wiki/Special:FilePath/2021_Chevrolet_Tahoe_Z71.jpg?width=1200",
    9:  "https://commons.wikimedia.org/wiki/Special:FilePath/Audi_RS6_Avant_122405.jpg?width=1200",
    10: "https://commons.wikimedia.org/wiki/Special:FilePath/Subaru_WRX_STI_S209.jpg?width=1200",
    11: "https://commons.wikimedia.org/wiki/Special:FilePath/2021_Mercedes-AMG_G63.jpg?width=1200",
    12: "https://commons.wikimedia.org/wiki/Special:FilePath/Hyundai_Ioniq_5_N_IMG_9544.jpg?width=1200"
}

DEFAULT_COLORS = [
    {"color_id": 1, "color_name": "Pearl White", "hex_code": "#F8F9FA", "finish_type": "Pearl", "search_keyword": "white"},
    {"color_id": 2, "color_name": "Midnight Black", "hex_code": "#141619", "finish_type": "Metallic", "search_keyword": "black"},
    {"color_id": 3, "color_name": "Rally Red", "hex_code": "#D90429", "finish_type": "Gloss", "search_keyword": "red"},
    {"color_id": 4, "color_name": "Nitro Electric Blue", "hex_code": "#0066FF", "finish_type": "Metallic", "search_keyword": "blue"},
    {"color_id": 5, "color_name": "Stealth Nardo Grey", "hex_code": "#6C757D", "finish_type": "Matte", "search_keyword": "grey"},
    {"color_id": 6, "color_name": "British Racing Green", "hex_code": "#085F38", "finish_type": "Metallic", "search_keyword": "green"},
    {"color_id": 7, "color_name": "Solaris Sunset Orange", "hex_code": "#F76707", "finish_type": "Pearl", "search_keyword": "orange"},
    {"color_id": 8, "color_name": "Liquid Titanium Silver", "hex_code": "#ADB5BD", "finish_type": "Metallic", "search_keyword": "silver"}
]

DEFAULT_ACCESSORIES = [
    {"accessory_id": 101, "accessory_name": "Carbon Fiber GT Wing Spoiler", "price": 850.0, "part_slot": "spoiler", "style_variant": "GT Swan-Neck Wing", "search_keyword": "GT wing spoiler"},
    {"accessory_id": 102, "accessory_name": "Carbon Ducktail Lip Spoiler", "price": 580.0, "part_slot": "spoiler", "style_variant": "Ducktail Trunk Lip", "search_keyword": "ducktail spoiler"},
    {"accessory_id": 103, "accessory_name": "Time-Attack Dual-Deck Wing", "price": 1290.0, "part_slot": "spoiler", "style_variant": "Motorsport Dual-Deck", "search_keyword": "race wing spoiler"},
    {"accessory_id": 104, "accessory_name": "19\" Forged Gold Sport Rims", "price": 1850.0, "part_slot": "wheels", "style_variant": "Forged Y-Spoke Gold", "search_keyword": "gold wheels rims"},
    {"accessory_id": 105, "accessory_name": "20\" Deep-Dish 5-Spoke Track Rims", "price": 2150.0, "part_slot": "wheels", "style_variant": "Deep-Dish 5-Spoke", "search_keyword": "custom alloy wheels"},
    {"accessory_id": 106, "accessory_name": "19\" Aero Carbon Turbofan Discs", "price": 2490.0, "part_slot": "wheels", "style_variant": "Aero Carbon Turbofan", "search_keyword": "black sport wheels"},
    {"accessory_id": 107, "accessory_name": "Aero Widebody Kit & Side Skirts", "price": 2400.0, "part_slot": "bodykit", "style_variant": "Full Widebody Fender Kit", "search_keyword": "widebody kit"},
    {"accessory_id": 108, "accessory_name": "Street Carbon Rocker Splitters", "price": 1350.0, "part_slot": "bodykit", "style_variant": "Carbon Side Skirts", "search_keyword": "lowered side skirts bodykit"},
    {"accessory_id": 109, "accessory_name": "Front Carbon Lip Splitter", "price": 540.0, "part_slot": "front_lip", "style_variant": "Carbon Chin + Canards", "search_keyword": "front lip splitter"},
    {"accessory_id": 110, "accessory_name": "Street Chin Spoiler Blade", "price": 390.0, "part_slot": "front_lip", "style_variant": "Aero Front Lip", "search_keyword": "custom front bumper"},
    {"accessory_id": 111, "accessory_name": "Smoked Sequential LED Taillights", "price": 620.0, "part_slot": "taillights", "style_variant": "Smoked LED Lightbar", "search_keyword": "LED taillights rear"},
    {"accessory_id": 112, "accessory_name": "Cyber Halo Ring Taillights", "price": 740.0, "part_slot": "taillights", "style_variant": "Quad Halo Rings", "search_keyword": "custom tail lights rear"},
    {"accessory_id": 113, "accessory_name": "Quad Titanium Exhaust Diffuser", "price": 920.0, "part_slot": "exhaust", "style_variant": "Quad Burnt-Titanium Tips", "search_keyword": "quad exhaust diffuser"},
    {"accessory_id": 114, "accessory_name": "Dual Oversized Carbon-Tip Cannon Exhaust", "price": 780.0, "part_slot": "exhaust", "style_variant": "Dual Carbon Cannons", "search_keyword": "custom exhaust rear"},
    {"accessory_id": 115, "accessory_name": "Aero Roof Rack & Cargo Box", "price": 350.0, "part_slot": "roof", "style_variant": "Touring Roof Cargo Box", "search_keyword": "roof box cargo"},
    {"accessory_id": 116, "accessory_name": "Low-Profile Aluminium Ski & Bike Rack", "price": 460.0, "part_slot": "roof", "style_variant": "Expedition Crossbars", "search_keyword": "roof rack"},
    {"accessory_id": 117, "accessory_name": "Cyber Underglow LED Kit", "price": 390.0, "part_slot": "underglow", "style_variant": "Neon Cyan Underglow", "search_keyword": "neon underglow night"},
    {"accessory_id": 118, "accessory_name": "Dual-Zone Racing Strobe Underglow", "price": 520.0, "part_slot": "underglow", "style_variant": "Ultraviolet Street Glow", "search_keyword": "LED underglow night"}
]

@app.template_filter("currency")
def currency_filter(val):
    try: return f"${float(val or 0):,.2f}"
    except (ValueError, TypeError): return "$0.00"

@app.template_filter("currency0")
def currency0_filter(val):
    try: return f"${float(val or 0):,.0f}"
    except (ValueError, TypeError): return "$0"

def sanitize_row(row):
    clean = {}
    for k, v in row.items():
        if isinstance(v, Decimal): clean[k] = float(v)
        elif isinstance(v, (date, datetime)): clean[k] = v.isoformat()
        else: clean[k] = v
    return clean

def query_db(sql, params=(), fetch=True, is_proc=False):
    conn = mysql.connector.connect(**DB_CONFIG)
    cursor = conn.cursor(dictionary=True)
    try:
        if is_proc:
            cursor.callproc(sql, params)
            conn.commit()
            return True
        cursor.execute(sql, params)
        if fetch:
            rows = cursor.fetchall()
            return [sanitize_row(r) for r in rows]
        conn.commit()
        return cursor.lastrowid
    finally:
        cursor.close()
        conn.close()

def login_required(f):
    @wraps(f)
    def decorated(*args, **kwargs):
        if "role" not in session or "username" not in session:
            session.clear()
            return redirect(url_for("login"))
        return f(*args, **kwargs)
    return decorated

def admin_required(f):
    @wraps(f)
    def decorated(*args, **kwargs):
        if session.get("role") != "admin":
            flash("Administrator access required.", "danger")
            return redirect(url_for("index"))
        return f(*args, **kwargs)
    return decorated

def extract_cdn_image_urls(raw_html, stock_url):
    cleaned = html_lib.unescape(raw_html).replace("\\/", "/")
    found = []
    for oip in re.findall(r'https?://tse[1-4]\.mm\.bing\.net/th(?:\?id=|/id/)OIP\.[A-Za-z0-9_\-\.]+', cleaned):
        base_oip = oip.split("&")[0].split("?pid=")[0]
        sep = "&" if "?" in base_oip else "?"
        hd_thumb = f"{base_oip}{sep}w=1200&h=675&c=7&rs=1&p=0"
        if hd_thumb not in found and hd_thumb != stock_url: found.append(hd_thumb)
    for m in re.findall(r'(?:murl|imgurl)"?\s*:\s*"?(https?://[^"\'&\s<>]+\.(?:jpg|jpeg|png|webp))', cleaned, re.IGNORECASE):
        if m not in found and m != stock_url: found.append(m)
    return found

def fetch_combined_build_photos(make_name, model_name, year, color_kw, mods_kw_list, stock_url):
    car_name = f"{make_name} {model_name}".strip()
    combined_mods = " ".join(mods_kw_list[:2]).strip()
    search_parts = [f'"{make_name}"', f'"{model_name.split()[0]}"']
    if color_kw: search_parts.append(color_kw)
    if combined_mods: search_parts.append(combined_mods)

    full_query = " ".join(search_parts)
    encoded_q = urllib.parse.quote(full_query)
    headers = {
        "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64)",
        "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language": "en-US,en;q=0.9"
    }
    photos = []
    try:
        bing_url = f"https://www.bing.com/images/async?q={encoded_q}&first=1&count=25&adlt=strict"
        req = urllib.request.Request(bing_url, headers=headers)
        with urllib.request.urlopen(req, timeout=5, context=SSL_CTX) as resp:
            raw_html = resp.read().decode("utf-8", errors="ignore")
            for u in extract_cdn_image_urls(raw_html, stock_url):
                if u not in photos: photos.append(u)
                if len(photos) >= 8: break
    except Exception: pass
    if len(photos) < 4:
        try:
            yahoo_url = f"https://images.search.yahoo.com/search/images?p={encoded_q}"
            req2 = urllib.request.Request(yahoo_url, headers=headers)
            with urllib.request.urlopen(req2, timeout=5, context=SSL_CTX) as resp2:
                raw_html2 = resp2.read().decode("utf-8", errors="ignore")
                for u in extract_cdn_image_urls(raw_html2, stock_url):
                    if u not in photos: photos.append(u)
                    if len(photos) >= 8: break
        except Exception: pass
    return photos


def bootstrap_database():
    try:
        conn = mysql.connector.connect(host=DB_CONFIG["host"], user=DB_CONFIG["user"], password=DB_CONFIG["password"])
        cur = conn.cursor()
        cur.execute(f"CREATE DATABASE IF NOT EXISTS {DB_CONFIG['database']}")
        cur.execute(f"USE {DB_CONFIG['database']}")

        cur.execute("""
            CREATE TABLE IF NOT EXISTS admins (
                admin_id INT AUTO_INCREMENT PRIMARY KEY,
                username VARCHAR(50) NOT NULL UNIQUE,
                password VARCHAR(100) NOT NULL,
                full_name VARCHAR(100) NOT NULL,
                email VARCHAR(100) UNIQUE,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            ) ENGINE=InnoDB
        """)
        cur.execute("""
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
            ) ENGINE=InnoDB
        """)
        cur.execute("""
            CREATE TABLE IF NOT EXISTS car_look_images (
                look_id INT AUTO_INCREMENT PRIMARY KEY,
                car_id INT NOT NULL,
                search_signature VARCHAR(255) NOT NULL,
                image_url VARCHAR(500) NOT NULL,
                caption VARCHAR(255) DEFAULT NULL,
                INDEX idx_car_sig (car_id, search_signature)
            ) ENGINE=InnoDB
        """)

        for stmt in [
            "ALTER TABLE admins ADD COLUMN email VARCHAR(100) UNIQUE",
            "ALTER TABLE admins ADD COLUMN created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP",
            "ALTER TABLE colors ADD COLUMN hex_code VARCHAR(7) NOT NULL DEFAULT '#FFFFFF'",
            "ALTER TABLE colors ADD COLUMN finish_type VARCHAR(30) DEFAULT 'Metallic'",
            "ALTER TABLE colors ADD COLUMN search_keyword VARCHAR(60) NOT NULL DEFAULT 'exterior'",
            "ALTER TABLE accessories ADD COLUMN category VARCHAR(40) NOT NULL DEFAULT 'Exterior_3D'",
            "ALTER TABLE accessories ADD COLUMN part_slot VARCHAR(40) NOT NULL DEFAULT 'spoiler'",
            "ALTER TABLE accessories ADD COLUMN style_variant VARCHAR(40) DEFAULT 'custom'",
            "ALTER TABLE accessories ADD COLUMN search_keyword VARCHAR(100) NOT NULL DEFAULT 'custom modified'",
            "ALTER TABLE accessories ADD COLUMN stock_quantity INT NOT NULL DEFAULT 50",
            "ALTER TABLE accessories ADD COLUMN sold_quantity INT NOT NULL DEFAULT 0",
            "ALTER TABLE cars ADD COLUMN body_style VARCHAR(30) NOT NULL DEFAULT 'Sedan'",
            "ALTER TABLE cars ADD COLUMN base_msrp DECIMAL(10, 2) NOT NULL DEFAULT 28000.00",
            "ALTER TABLE cars ADD COLUMN image_url VARCHAR(500) NOT NULL DEFAULT ''",
            "ALTER TABLE cars ADD COLUMN torque_nm INT DEFAULT 0",
            "ALTER TABLE cars ADD COLUMN drivetrain VARCHAR(30) DEFAULT 'FWD'",
            "ALTER TABLE cars ADD COLUMN acceleration_0_60 DECIMAL(4, 2) DEFAULT 0.00",
            "ALTER TABLE cars ADD COLUMN top_speed_mph INT DEFAULT 0",
            "ALTER TABLE cars ADD COLUMN features_json TEXT DEFAULT NULL",
            "ALTER TABLE customers ADD COLUMN username VARCHAR(50) UNIQUE",
            "ALTER TABLE customers ADD COLUMN password VARCHAR(100) NOT NULL DEFAULT 'pass123'",
            "ALTER TABLE sales ADD COLUMN custom_build_summary TEXT DEFAULT NULL",
            "ALTER TABLE sales ADD COLUMN selected_photo_url VARCHAR(500) DEFAULT NULL",
            "ALTER TABLE sales ADD COLUMN payment_plan_type ENUM('Paid in Full', 'Installments') NOT NULL DEFAULT 'Paid in Full'",
            "ALTER TABLE sales ADD COLUMN total_installments INT NOT NULL DEFAULT 1",
            "ALTER TABLE sales ADD COLUMN installments_paid INT NOT NULL DEFAULT 1",
            "ALTER TABLE sales ADD COLUMN monthly_installment_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00",
            "ALTER TABLE sales ADD COLUMN amount_paid DECIMAL(10, 2) NOT NULL DEFAULT 0.00",
            "ALTER TABLE sales ADD COLUMN remaining_balance DECIMAL(10, 2) NOT NULL DEFAULT 0.00",
            "ALTER TABLE sales ADD COLUMN next_installment_date DATE DEFAULT NULL",
            "ALTER TABLE car_look_images ADD COLUMN search_signature VARCHAR(255) NOT NULL DEFAULT 'default'",
            "ALTER TABLE car_accessories ADD COLUMN stock_quantity INT NOT NULL DEFAULT 50",
            "ALTER TABLE car_accessories ADD COLUMN sold_quantity INT NOT NULL DEFAULT 0"
        ]:
            try:
                cur.execute(stmt)
                conn.commit()
            except Exception:
                pass

        extended_specs = [
            ("FWD", 7.4, 115, json.dumps(["eCVT Hybrid", "Toyota Safety Sense", "Dual Climate", "Power Moonroof"]), 1),
            ("FWD", 7.3, 137, json.dumps(["Honda Sensing", "Bose Premium Audio", "One-Touch Moonroof", "Apple CarPlay"]), 2),
            ("RWD", 4.3, 155, json.dumps(["MagneRide", "Brembo Brakes", "Drive Modes", "Line-Lock", "Track Apps"]), 3),
            ("AWD", 3.4, 180, json.dumps(["M xDrive AWD", "Carbon Roof", "M Sport Diff", "Adaptive M Suspension"]), 4),
            ("RWD", 3.5, 191, json.dumps(["PASM", "Sport Chrono", "Rear-Axle Steering", "Torque Vectoring Plus"]), 5),
            ("AWD", 1.99, 200, json.dumps(["Tri-Motor AWD", "Autopilot", "Panoramic Roof", "22-Speaker Audio"]), 6),
            ("AWD", 2.5, 205, json.dumps(["ATTESA E-TS AWD", "Carbon Ceramic Brakes", "Bilstein DampTronic"]), 7),
            ("4WD", 7.1, 115, json.dumps(["Air Ride Adaptive", "Panoramic Sunroof", "Magnetic Ride Control"]), 8),
            ("AWD", 3.3, 190, json.dumps(["Quattro AWD", "Dynamic Ride Control", "Bang & Olufsen 3D Sound", "HD Matrix LED"]), 9),
            ("AWD", 5.4, 145, json.dumps(["Symmetrical AWD", "EyeSight Assist", "Quick-Ratio Steering", "Power Moonroof"]), 10),
            ("4WD", 4.5, 137, json.dumps(["3 Locking Differentials", "Burmester Sound", "AMG Ride Control", "AMG Exhaust"]), 11),
            ("AWD", 3.2, 161, json.dumps(["N e-Shift", "N Grin Boost", "Electronically Controlled Suspension", "Vision Roof"]), 12)
        ]
        for sp in extended_specs:
            try: cur.execute("UPDATE cars SET drivetrain=%s, acceleration_0_60=%s, top_speed_mph=%s, features_json=%s WHERE car_id=%s", sp)
            except Exception: pass

        torque_map = { 1:221, 2:240, 3:569, 4:650, 5:530, 6:1420, 7:652, 8:519, 9:800, 10:393, 11:850, 12:740 }
        for cid, tq in torque_map.items():
            cur.execute("UPDATE cars SET torque_nm = %s WHERE car_id = %s", (tq, cid))

        for cid, exact_url in VERIFIED_CAR_IMAGES.items():
            cur.execute("UPDATE cars SET image_url = %s WHERE car_id = %s", (exact_url, cid))

        try:
            cur.execute("TRUNCATE TABLE car_look_images")
            conn.commit()
        except Exception:
            pass

        cur.execute("INSERT IGNORE INTO admins (username, password, full_name, email) VALUES ('admin', 'admin123', 'Dealership Administrator', 'admin@autopulse.local')")

        for c in DEFAULT_COLORS:
            try:
                cur.execute("""
                    INSERT INTO colors (color_name, hex_code, finish_type, search_keyword)
                    VALUES (%s, %s, %s, %s)
                    ON DUPLICATE KEY UPDATE hex_code=%s, finish_type=%s, search_keyword=%s
                """, (c["color_name"], c["hex_code"], c["finish_type"], c["search_keyword"],
                      c["hex_code"], c["finish_type"], c["search_keyword"]))
            except Exception: pass

        for a in DEFAULT_ACCESSORIES:
            try:
                cur.execute("""
                    INSERT INTO accessories (accessory_name, price, category, part_slot, style_variant, search_keyword)
                    VALUES (%s, %s, 'Exterior_3D', %s, %s, %s)
                    ON DUPLICATE KEY UPDATE price=%s, part_slot=%s, style_variant=%s, search_keyword=%s
                """, (a["accessory_name"], a["price"], a["part_slot"], a["style_variant"], a["search_keyword"],
                      a["price"], a["part_slot"], a["style_variant"], a["search_keyword"]))
            except Exception: pass
            
        cur.execute("INSERT IGNORE INTO car_colors (car_id, color_id) SELECT c.car_id, col.color_id FROM cars c CROSS JOIN colors col")
        cur.execute("INSERT IGNORE INTO car_accessories (car_id, accessory_id) SELECT c.car_id, a.accessory_id FROM cars c CROSS JOIN accessories a")

        cur.execute("UPDATE car_accessories SET stock_quantity = 0, sold_quantity = 50 WHERE car_id = 1 AND accessory_id IN (101, 105)")
        cur.execute("UPDATE car_accessories SET stock_quantity = 0, sold_quantity = 50 WHERE car_id = 3 AND accessory_id = 103")
        cur.execute("UPDATE car_accessories SET stock_quantity = 0, sold_quantity = 50 WHERE car_id = 6 AND accessory_id = 112")
        conn.commit()

        cur.execute("""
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
            LEFT JOIN customers cu ON s.customer_id = cu.customer_id
        """)

        cur.execute("""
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
            ORDER BY c.car_id
        """)
        
        cur.execute("""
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
            ORDER BY c.car_id, a.part_slot, a.accessory_name
        """)

        cur.execute("""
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
            JOIN colors col ON i.color_id = col.color_id
        """)

        cur.execute("""
            CREATE OR REPLACE VIEW vw_customer_stats AS
            SELECT 
                cu.customer_id, cu.username, cu.first_name, cu.last_name, cu.email, cu.phone, cu.address,
                COUNT(s.sale_id) AS cars_bought,
                COALESCE(SUM(s.final_price), 0) AS total_contract_value,
                COALESCE(SUM(s.amount_paid), 0) AS total_paid_to_date,
                COALESCE(SUM(s.remaining_balance), 0) AS total_remaining_balance,
                MIN(s.next_installment_date) AS next_upcoming_installment,
                GROUP_CONCAT(CONCAT(c.manufacture_year, ' ', ma.make_name, ' ', mo.model_name, ' [', s.payment_plan_type, 
                                    IF(s.next_installment_date IS NOT NULL, CONCAT(' — Next Due: ', s.next_installment_date), ''), ']') SEPARATOR ' • ') AS owned_vehicles
            FROM customers cu
            LEFT JOIN sales s ON cu.customer_id = s.customer_id
            LEFT JOIN inventory i ON s.vin = i.vin
            LEFT JOIN cars c ON i.car_id = c.car_id
            LEFT JOIN models mo ON c.model_id = mo.model_id
            LEFT JOIN makes ma ON mo.make_id = ma.make_id
            GROUP BY cu.customer_id
        """)

        cur.execute("DROP PROCEDURE IF EXISTS sp_process_sale_with_savepoint")
        cur.execute("""
            CREATE PROCEDURE sp_process_sale_with_savepoint(
                IN p_vin VARCHAR(17),
                IN p_car_id INT,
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
                IN p_photo_url VARCHAR(500),
                IN p_accessory_ids VARCHAR(255)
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
                            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Transaction failed. Rolled back.';
                        END;
                        INSERT INTO sales (
                            vin, customer_id, sale_date, final_price, financing_method, payment_plan_type, 
                            total_installments, installments_paid, monthly_installment_amount, amount_paid, 
                            remaining_balance, next_installment_date, custom_build_summary, selected_photo_url
                        ) VALUES (
                            p_vin, p_customer_id, CURRENT_DATE, p_final_price, p_financing_method, p_plan_type, 
                            p_total_inst, p_paid_inst, p_monthly_amt, p_amt_paid, p_rem_bal, p_next_due,
                            p_custom_summary, p_photo_url
                        );
                        
                        IF p_accessory_ids IS NOT NULL AND p_accessory_ids != '' THEN
                            UPDATE car_accessories 
                            SET stock_quantity = GREATEST(0, stock_quantity - 1), 
                                sold_quantity = sold_quantity + 1 
                            WHERE car_id = p_car_id 
                            AND FIND_IN_SET(accessory_id, p_accessory_ids) > 0;
                        END IF;
                        
                        COMMIT;
                    END;
                ELSE
                    ROLLBACK;
                    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Vehicle is not available for sale.';
                END IF;
            END
        """)

        conn.commit()
        cur.close()
        conn.close()
    except Exception as e:
        print("Bootstrap note:", e)


LOGIN_HTML = r"""
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>AutoPulse Dealership — Sign In</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet">
    <style>
        body { min-height: 100vh; background: radial-gradient(circle at 50% 25%, #1e293b 0%, #0b0f17 100%); display: flex; align-items: center; justify-content: center; font-family: 'Segoe UI', system-ui, sans-serif; color: #f8f9fa; }
        .auth-card { background: #161c28; border: 1px solid rgba(255,255,255,0.12); border-radius: 16px; box-shadow: 0 20px 50px rgba(0,0,0,0.65); max-width: 560px; width: 100%; padding: 36px; }
        .form-control { background: #0f141d; border-color: #2e384d; color: #fff; }
        .form-control:focus { background: #141b27; color: #fff; border-color: #0d6efd; box-shadow: none; }
        .nav-pills .nav-link { color: #adb5bd; background: rgba(255,255,255,0.05); border-radius: 8px; font-size: 14px; }
        .nav-pills .nav-link.active { color: #fff; background: #0d6efd; }
    </style>
</head>
<body>
<div class="container py-4">
    <div class="auth-card mx-auto">
        <div class="text-center mb-4"><h3 class="fw-bold mb-1">AutoPulse Dealership</h3><small class="text-secondary">Sign in or register a new account</small></div>
        {% with messages = get_flashed_messages(with_categories=true) %}
          {% if messages %}{% for category, message in messages %}<div class="alert alert-{{ category }} py-2 small">{{ message }}</div>{% endfor %}{% endif %}
        {% endwith %}
        <ul class="nav nav-pills nav-fill gap-2 mb-4" role="tablist">
            <li class="nav-item"><button class="nav-link active fw-bold" data-bs-toggle="pill" data-bs-target="#pill-login" type="button">Sign In</button></li>
            <li class="nav-item"><button class="nav-link fw-bold" data-bs-toggle="pill" data-bs-target="#pill-register-user" type="button">Register User</button></li>
            <li class="nav-item"><button class="nav-link fw-bold" data-bs-toggle="pill" data-bs-target="#pill-register-admin" type="button">Register Admin</button></li>
        </ul>
        <div class="tab-content">
            <div class="tab-pane fade show active" id="pill-login">
                <form method="POST" action="/login">
                    <div class="mb-3"><label class="form-label small text-secondary fw-bold text-uppercase">Username</label><input type="text" name="username" class="form-control form-control-lg" required></div>
                    <div class="mb-4"><label class="form-label small text-secondary fw-bold text-uppercase">Password</label><input type="password" name="password" class="form-control form-control-lg" required></div>
                    <button type="submit" class="btn btn-primary btn-lg w-100 fw-bold">Sign In</button>
                </form>
            </div>
            <div class="tab-pane fade" id="pill-register-user">
                <form method="POST" action="/register_user">
                    <div class="row g-2 mb-2">
                        <div class="col"><label class="form-label small text-secondary fw-semibold">First Name</label><input type="text" name="first_name" class="form-control" required></div>
                        <div class="col"><label class="form-label small text-secondary fw-semibold">Last Name</label><input type="text" name="last_name" class="form-control" required></div>
                    </div>
                    <div class="row g-2 mb-2">
                        <div class="col"><label class="form-label small text-secondary fw-semibold">Username</label><input type="text" name="username" class="form-control" required></div>
                        <div class="col"><label class="form-label small text-secondary fw-semibold">Password</label><input type="password" name="password" class="form-control" required></div>
                    </div>
                    <div class="row g-2 mb-2">
                        <div class="col"><label class="form-label small text-secondary fw-semibold">Email</label><input type="email" name="email" class="form-control" required></div>
                        <div class="col"><label class="form-label small text-secondary fw-semibold">Phone</label><input type="text" name="phone" class="form-control" required></div>
                    </div>
                    <div class="mb-3"><label class="form-label small text-secondary fw-semibold">Address</label><input type="text" name="address" class="form-control" required></div>
                    <button type="submit" class="btn btn-success btn-lg w-100 fw-bold">Register User Account</button>
                </form>
            </div>
            <div class="tab-pane fade" id="pill-register-admin">
                <form method="POST" action="/register_admin">
                    <div class="mb-2"><label class="form-label small text-secondary fw-semibold">Administrator Full Name</label><input type="text" name="full_name" class="form-control" required></div>
                    <div class="mb-2"><label class="form-label small text-secondary fw-semibold">Admin Email</label><input type="email" name="email" class="form-control" required></div>
                    <div class="row g-2 mb-3">
                        <div class="col"><label class="form-label small text-secondary fw-semibold">Admin Username</label><input type="text" name="username" class="form-control" required></div>
                        <div class="col"><label class="form-label small text-secondary fw-semibold">Admin Password</label><input type="password" name="password" class="form-control" required></div>
                    </div>
                    <button type="submit" class="btn btn-warning btn-lg w-100 fw-bold text-dark">Register Admin Account</button>
                </form>
            </div>
        </div>
    </div>
</div>
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
"""

PORTAL_HTML = r"""
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>AutoPulse Portal</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet">
    <script>
        const STUDIO_CARS_MAP = {{ studio_cars_json | safe }};
        const STUDIO_COLORS_LIST = {{ colors_json | safe }};
        const STUDIO_ACCESSORIES_LIST = {{ accessories_json | safe }};
        const CAR_ACC_STOCK = {{ car_acc_stock_json | safe }};
    </script>
    <style>
        body { background-color: #eef1f6; font-family: 'Segoe UI', system-ui, sans-serif; }
        .kpi-card { border-left: 5px solid #0d6efd; border-radius: 10px; }
        .photo-stage-wrapper { position: relative; width: 100%; aspect-ratio: 16 / 9; background: #0b0e14; border-radius: 14px; overflow: hidden; box-shadow: 0 14px 34px rgba(0,0,0,0.4); border: 2px solid #252b3b; }
        #dynamic-car-photo { width: 100%; height: 100%; object-fit: cover; display: block; transition: opacity 0.2s ease-in-out; }
        .hud-top-left { position: absolute; top: 14px; left: 14px; background: rgba(11, 14, 20, 0.88); color: #fff; padding: 10px 16px; border-radius: 10px; border: 1px solid rgba(255,255,255,0.18); z-index: 10; max-width: 62%; }
        .hud-top-right { position: absolute; top: 14px; right: 14px; background: rgba(11, 14, 20, 0.9); color: #fff; padding: 10px 16px; border-radius: 10px; border: 1px solid rgba(255,193,7,0.5); text-align: right; z-index: 10; }
        .hud-bottom-bar { position: absolute; bottom: 10px; left: 14px; right: 14px; display: flex; justify-content: space-between; align-items: center; background: rgba(11, 14, 20, 0.9); color: #dee2e6; padding: 8px 14px; border-radius: 8px; font-size: 12px; z-index: 10; }
        .thumb-strip-img { width: 110px; height: 64px; object-fit: cover; border-radius: 8px; cursor: pointer; border: 3px solid transparent; opacity: 0.7; transition: all 0.15s; }
        .thumb-strip-img:hover { opacity: 1; transform: translateY(-2px); }
        .thumb-strip-img.active { border-color: #0d6efd; opacity: 1; box-shadow: 0 0 10px rgba(13,110,253,0.6); }
        .part-tab-btn { border-radius: 20px; font-size: 13px; font-weight: 600; padding: 8px 16px; border: 2px solid #ced4da; background: #fff; color: #212529; cursor: pointer; transition: all 0.15s; }
        .part-tab-btn:hover { border-color: #0d6efd; background: #f1f6ff; }
        .part-tab-btn.active { background: #0d6efd; color: #fff; border-color: #0d6efd; box-shadow: 0 3px 10px rgba(13,110,253,0.35); }
        .part-tab-btn.has-mod { border-color: #198754; background: #e8f8f0; color: #0f5132; }
        .part-tab-btn.has-mod.active { background: #198754; color: #fff; border-color: #198754; }
        .color-swatch { width: 38px; height: 38px; border-radius: 50%; display: inline-block; cursor: pointer; border: 3px solid #ced4da; transition: transform 0.15s, border-color 0.15s; margin: 4px; }
        .color-swatch:hover { transform: scale(1.12); }
        .color-swatch.active { transform: scale(1.22); border-color: #0d6efd; box-shadow: 0 0 10px rgba(13,110,253,0.8); }
        .style-option-card { cursor: pointer; border: 2px solid #dee2e6; border-radius: 10px; padding: 12px 14px; background: #fff; transition: all 0.15s; user-select: none; }
        .style-option-card:hover { background-color: #f8f9fa; border-color: #0d6efd; }
        .style-option-card.active { background-color: #e7f1ff; border-color: #0d6efd; box-shadow: 0 2px 8px rgba(13,110,253,0.2); }
        .car-grid-card { border-radius: 12px; overflow: hidden; transition: transform 0.2s, box-shadow 0.2s; }
        .car-grid-card:hover { transform: translateY(-4px); box-shadow: 0 10px 24px rgba(0,0,0,0.12); }
    </style>
</head>
<body>

<nav class="navbar navbar-dark bg-dark mb-4 shadow-sm">
    <div class="container-fluid px-4">
        <div class="d-flex align-items-center gap-3">
            {% if is_admin %}
                <span class="navbar-brand fw-bold mb-0">AutoPulse — Admin Console</span>
                <span class="badge bg-warning text-dark">{{ session.get('full_name', 'Admin') }}</span>
            {% else %}
                <span class="navbar-brand fw-bold mb-0">AutoPulse Showroom & Customizer</span>
                <span class="badge bg-info text-dark">{{ session.get('full_name', 'Customer') }}</span>
            {% endif %}
        </div>
        <div class="d-flex align-items-center gap-2">
            {% if is_admin %}
                <button class="btn btn-outline-info btn-sm" type="button" data-bs-toggle="modal" data-bs-target="#addInventoryModal">+ Add Vehicle</button>
                <button class="btn btn-success btn-sm fw-bold" type="button" data-bs-toggle="modal" data-bs-target="#recordSaleModal">$ Record Sale</button>
            {% endif %}
            <a href="/logout" class="btn btn-danger btn-sm fw-semibold ms-2">Sign Out</a>
        </div>
    </div>
</nav>

<div class="container-fluid px-4 pb-5">
    {% with messages = get_flashed_messages(with_categories=true) %}
      {% if messages %}{% for category, message in messages %}<div class="alert alert-{{ category }} alert-dismissible fade show">{{ message }}<button type="button" class="btn-close" data-bs-dismiss="alert"></button></div>{% endfor %}{% endif %}
    {% endwith %}

    {% if is_admin and kpi %}
    <div class="row g-3 mb-4">
        <div class="col-md-3">
            <div class="card kpi-card shadow-sm p-3"><small class="text-muted text-uppercase fw-bold">Available Cars</small><h4 class="mb-0 mt-1">{{ kpi.available_cars }}</h4></div>
        </div>
        <div class="col-md-3">
            <div class="card kpi-card shadow-sm p-3" style="border-left-color: #dc3545;"><small class="text-muted text-uppercase fw-bold">Cars Sold</small><h4 class="mb-0 mt-1">{{ kpi.total_sold }}</h4></div>
        </div>
        <div class="col-md-3">
            <div class="card kpi-card shadow-sm p-3" style="border-left-color: #6f42c1;"><small class="text-muted text-uppercase fw-bold">Total Contract Revenue</small><h4 class="mb-0 mt-1 text-primary">{{ kpi.total_revenue | currency }}</h4></div>
        </div>
        <div class="col-md-3">
            <div class="card kpi-card shadow-sm p-3" style="border-left-color: #198754;"><small class="text-muted text-uppercase fw-bold">Net Dealership Profit</small><h4 class="mb-0 mt-1 text-success">{{ kpi.total_profit | currency }}</h4></div>
        </div>
    </div>
    {% endif %}

    <ul class="nav nav-tabs mb-3" role="tablist">
        {% if is_admin %}
        <li class="nav-item"><button class="nav-link active fw-bold" id="nav-btn-acc-inventory" data-bs-toggle="tab" data-bs-target="#tab-acc-inventory" type="button">📦 Accessory Inventory (Per-Car)</button></li>
        <li class="nav-item"><button class="nav-link fw-bold" id="nav-btn-cars" data-bs-toggle="tab" data-bs-target="#tab-cars-list" type="button">🚗 All Lot Vehicles ({{ inventory|length }})</button></li>
        <li class="nav-item"><button class="nav-link fw-bold text-primary" id="nav-btn-sales" data-bs-toggle="tab" data-bs-target="#tab-admin-sales" type="button">📊 Buyer & Revenue Ledger ({{ sales|length }})</button></li>
        {% else %}
        <li class="nav-item"><button class="nav-link active fw-bold" id="nav-btn-studio" data-bs-toggle="tab" data-bs-target="#tab-studio" type="button">🔧 Interactive Car Customizer</button></li>
        <li class="nav-item"><button class="nav-link fw-bold" id="nav-btn-specs" data-bs-toggle="tab" data-bs-target="#tab-specs" type="button">📖 Vehicle Specifications</button></li>
        <li class="nav-item"><button class="nav-link fw-bold" id="nav-btn-saved-builds" data-bs-toggle="tab" data-bs-target="#tab-saved-builds" type="button">💾 Saved Custom Designs ({{ my_saved_builds|length }})</button></li>
        <li class="nav-item"><button class="nav-link fw-semibold" id="nav-btn-garage" data-bs-toggle="tab" data-bs-target="#tab-my-garage" type="button">🏆 My Purchased Cars ({{ my_purchases|length }})</button></li>
        {% endif %}
    </ul>

    <div class="tab-content bg-white p-4 rounded shadow-sm border">
        
        {% if not is_admin %}
        <div class="tab-pane fade show active" id="tab-studio">
            <div class="d-flex flex-wrap align-items-center gap-2 mb-3 pb-3 border-bottom" id="part-buttons-bar">
                <span class="small fw-bold text-uppercase text-muted me-1">1. Select Part:</span>
                <button type="button" class="part-tab-btn active" id="btn-slot-spoiler" data-slot="spoiler">🪽 Rear Wing / Spoiler</button>
                <button type="button" class="part-tab-btn" id="btn-slot-wheels" data-slot="wheels">⚙️ Wheels & Rims</button>
                <button type="button" class="part-tab-btn" id="btn-slot-bodykit" data-slot="bodykit">🛡️ Widebody & Side Skirts</button>
                <button type="button" class="part-tab-btn" id="btn-slot-front_lip" data-slot="front_lip">⚡ Front Bumper Splitter</button>
                <button type="button" class="part-tab-btn" id="btn-slot-taillights" data-slot="taillights">🚨 LED Taillights</button>
                <button type="button" class="part-tab-btn" id="btn-slot-exhaust" data-slot="exhaust">🔥 Exhaust System</button>
                <button type="button" class="part-tab-btn" id="btn-slot-roof" data-slot="roof">🧳 Roof Rack / Box</button>
                <button type="button" class="part-tab-btn" id="btn-slot-underglow" data-slot="underglow">✨ Night Underglow</button>
                <button type="button" class="part-tab-btn" id="btn-slot-paint" data-slot="paint">🎨 Exterior Paint Color</button>
            </div>

            <div class="row g-4">
                <div class="col-lg-8">
                    <div class="photo-stage-wrapper">
                        <div class="hud-top-left">
                            <span class="badge bg-primary mb-1" id="hud-body-badge">Sedan</span>
                            <h5 class="mb-0 fw-bold" id="hud-car-title">Select a Vehicle</h5>
                            <small class="text-warning fw-semibold d-block text-truncate" id="hud-look-caption">Factory Stock Look</small>
                        </div>
                        <div class="hud-top-right">
                            <small class="text-secondary d-block">FINAL BUILD PRICE</small>
                            <h3 class="mb-0 text-warning fw-bold" id="hud-total-price">$0.00</h3>
                            <small class="text-info" id="hud-mods-count">Factory Stock Configuration</small>
                        </div>
                        <img id="dynamic-car-photo" referrerpolicy="no-referrer" src="" alt="Customized Car Photograph">
                        <div class="hud-bottom-bar">
                            <span id="photo-status-text" class="small text-info fw-semibold text-truncate me-2">Showing verified factory stock photo</span>
                            <div class="d-flex gap-2 flex-shrink-0">
                                <button type="button" class="btn btn-warning btn-sm py-0 px-2 fw-bold text-dark" id="btn-render-combined-look">✨ Render Combined Final Look</button>
                                <button type="button" class="btn btn-outline-info btn-sm py-0 px-2" id="btn-cycle-photo">🔄 Next Angle</button>
                                <button type="button" class="btn btn-outline-light btn-sm py-0 px-2" id="btn-stock-photo">Stock Photo</button>
                            </div>
                        </div>
                    </div>
                    <div class="mt-2 d-flex align-items-center gap-2 overflow-auto py-1" id="photo-thumbnails-strip"></div>
                    <div class="card mt-2 border-0 bg-light p-3">
                        <div class="d-flex justify-content-between align-items-center mb-2">
                            <span class="fw-bold small text-uppercase text-muted">Equipped Customizations</span>
                            <div class="d-flex gap-2">
                                <button type="button" class="btn btn-outline-secondary btn-sm py-0 px-2 fw-bold" id="btn-undo" onclick="undoLastAction()" disabled>↩️ Undo Step</button>
                                <button type="button" class="btn btn-outline-primary btn-sm py-0 px-2 fw-bold" onclick="saveCurrentBuild()">💾 Save Design</button>
                                <button type="button" class="btn btn-outline-danger btn-sm py-0 px-2" id="btn-reset-all">Reset All</button>
                            </div>
                        </div>
                        <div id="equipped-summary-badges" class="d-flex flex-wrap gap-2">
                            <span class="text-muted small">No customizations equipped yet — click any option on the right to add it to your build.</span>
                        </div>
                    </div>
                </div>

                <div class="col-lg-4">
                    <div class="mb-3">
                        <label class="form-label fw-bold text-uppercase small text-muted">Vehicle Model (12 Cars)</label>
                        <select id="select-studio-car" class="form-select form-select-lg fw-bold border-primary">
                            {% for c in studio_cars %}
                            <option value="{{ c.car_id }}">{{ c.display_name }} ({{ c.base_msrp | currency0 }})</option>
                            {% endfor %}
                        </select>
                    </div>

                    <div class="card border-primary shadow-sm mb-3">
                        <div class="card-header bg-primary text-white d-flex justify-content-between align-items-center">
                            <h6 class="mb-0 fw-bold" id="inspector-part-title">🪽 Rear Wing / Spoiler</h6>
                            <span class="badge bg-light text-dark" id="inspector-part-price">Stock ($0)</span>
                        </div>
                        <div class="card-body">
                            <div id="inspector-paint-panel" style="display:none;">
                                <label class="form-label fw-semibold small text-muted d-block">Click a Paint Color (<span id="selected-color-name" class="text-primary fw-bold">Factory Paint</span>)</label>
                                <div id="color-swatches-container" class="d-flex flex-wrap align-items-center mb-3"></div>
                                <button type="button" class="btn btn-outline-secondary btn-sm w-100" id="btn-reset-paint">Reset to Factory Paint</button>
                            </div>
                            <div id="inspector-part-panel">
                                <label class="form-label fw-semibold small text-muted">2. Click Any Option Below to Add to Final Build:</label>
                                <div id="part-style-options-list" class="d-grid gap-2" style="max-height:280px; overflow-y:auto;"></div>
                            </div>
                        </div>
                    </div>

                    <div class="card border-success bg-success bg-opacity-10 p-3 shadow-sm">
                        <div class="d-flex justify-content-between align-items-center mb-2">
                            <span class="fw-bold text-success small text-uppercase">Step 3: Final Inspection & Order</span>
                            <span class="badge bg-success" id="stock-availability-badge">Available</span>
                        </div>
                        <button type="button" id="btn-open-final-preview" class="btn btn-success btn-lg w-100 fw-bold shadow-sm">
                            👁️ Preview Final Car & Checkout
                        </button>
                    </div>
                </div>
            </div>
        </div>

        <div class="tab-pane fade" id="tab-specs">
            <h5 class="mb-3">Vehicle Specifications Catalog</h5>
            
            <div class="row g-4">
                {% for car in studio_cars %}
                <div class="col-lg-4 col-md-6">
                    <div class="card h-100 shadow-sm border border-secondary border-opacity-25">
                        <img src="{{ car.image_url }}" referrerpolicy="no-referrer" class="card-img-top" style="height:190px; object-fit:cover;" alt="{{ car.display_name }}">
                        <div class="card-body">
                            <h5 class="fw-bold mb-2">{{ car.display_name }}</h5>
                            <span class="badge bg-primary mb-3">{{ car.body_style }}</span>
                            <ul class="list-group list-group-flush small mb-3">
                                <li class="list-group-item d-flex justify-content-between px-0"><span class="text-muted">Engine Capacity</span><strong>{{ car.engine_capacity_cc }} cc</strong></li>
                                <li class="list-group-item d-flex justify-content-between px-0"><span class="text-muted">Horsepower</span><strong>{{ car.horsepower }} HP</strong></li>
                                <li class="list-group-item d-flex justify-content-between px-0"><span class="text-muted">Torque</span><strong>{{ car.torque_nm }} Nm</strong></li>
                                <li class="list-group-item d-flex justify-content-between px-0"><span class="text-muted">Transmission</span><strong>{{ car.transmission }}</strong></li>
                                <li class="list-group-item d-flex justify-content-between px-0"><span class="text-muted">Drivetrain</span><strong>{{ car.drivetrain }}</strong></li>
                                <li class="list-group-item d-flex justify-content-between px-0"><span class="text-muted">0-60 mph</span><strong>{{ car.acceleration_0_60 }} sec</strong></li>
                                <li class="list-group-item d-flex justify-content-between px-0"><span class="text-muted">Top Speed</span><strong>{{ car.top_speed_mph }} mph</strong></li>
                                <li class="list-group-item d-flex justify-content-between px-0"><span class="text-muted">Fuel Type</span><strong>{{ car.fuel_type }}</strong></li>
                            </ul>
                            
                            <div>
                                <small class="fw-bold text-uppercase text-muted d-block mb-2">Premium Features</small>
                                <div class="d-flex flex-wrap gap-1">
                                    {% for feature in car.features_list %}
                                    <span class="badge bg-secondary bg-opacity-10 border border-secondary text-dark fw-semibold py-1 px-2">{{ feature }}</span>
                                    {% endfor %}
                                </div>
                            </div>

                            <div class="mt-3 pt-3 border-top">
                                <small class="fw-bold text-uppercase text-danger d-block mb-2">Out of Stock Accessories</small>
                                <div class="d-flex flex-wrap gap-1">
                                    {% if car.out_of_stock_list %}
                                        {% for oos_acc in car.out_of_stock_list %}
                                        <span class="badge bg-danger bg-opacity-10 border border-danger text-danger fw-semibold px-2 py-1"><del>{{ oos_acc }}</del></span>
                                        {% endfor %}
                                    {% else %}
                                        <span class="text-muted small">All compatible accessories are available.</span>
                                    {% endif %}
                                </div>
                            </div>

                        </div>
                        <div class="card-footer bg-light d-flex justify-content-between align-items-center">
                            <span class="text-muted small">Starting at:</span><span class="fw-bold text-success fs-5">{{ car.base_msrp | currency0 }}</span>
                        </div>
                    </div>
                </div>
                {% endfor %}
            </div>
        </div>
        
        <div class="tab-pane fade" id="tab-saved-builds">
            <h5 class="mb-3">💾 My Saved Custom Designs</h5>
            {% if my_saved_builds %}
            <div class="table-responsive">
                <table class="table table-hover align-middle bg-white shadow-sm border">
                    <thead class="table-light">
                        <tr><th>Saved Date</th><th>Vehicle Model</th><th>Selected Paint</th><th>Equipped Customizations</th><th>Actions</th></tr>
                    </thead>
                    <tbody>
                        {% for b in my_saved_builds %}
                        <tr>
                            <td class="small">{{ b.saved_at }}</td>
                            <td class="fw-bold">{{ b.manufacture_year }} {{ b.make_name }} {{ b.model_name }}</td>
                            <td>
                                {% if b.paint_color_id %}
                                    <span style="display:inline-block;width:12px;height:12px;border-radius:50%;background:{{ b.hex_code }};border:1px solid #333;"></span> {{ b.color_name }}
                                {% else %}<span class="text-muted small">Factory Paint</span>{% endif %}
                            </td>
                            <td class="small text-primary fw-semibold" style="max-width:250px;">
                                <script>
                                    (function(){
                                        const accIds = {{ b.accessories_json | safe }};
                                        if (accIds.length === 0) { document.write('<span class="text-muted">No custom parts equipped</span>'); return; }
                                        const names = accIds.map(id => { const a = STUDIO_ACCESSORIES_LIST.find(a=>a.accessory_id==id); return a?a.accessory_name:''; }).filter(n=>n);
                                        document.write(names.join(' • '));
                                    })();
                                </script>
                            </td>
                            <td>
                                <button class="btn btn-sm btn-primary fw-bold me-2" onclick="resumeSavedBuild({{ b.car_id }}, {{ b.paint_color_id or 'null' }}, '{{ b.accessories_json | replace("'", "\\'") }}')">Resume Design</button>
                                <form method="POST" action="/api/delete_build/{{ b.build_id }}" class="d-inline"><button class="btn btn-sm btn-outline-danger">Delete</button></form>
                            </td>
                        </tr>
                        {% endfor %}
                    </tbody>
                </table>
            </div>
            {% else %}
            <div class="alert alert-secondary">You have no saved designs yet. Use the Interactive Car Customizer to create and save one.</div>
            {% endif %}
        </div>

        <div class="tab-pane fade" id="tab-my-garage">
            <h5 class="mb-3">🏆 My Purchased Cars</h5>
            {% if my_purchases %}
            <div class="row g-3">
                {% for p in my_purchases %}
                <div class="col-md-6">
                    <div class="card border shadow-sm h-100">
                        <img src="{{ p.selected_photo_url }}" referrerpolicy="no-referrer" class="card-img-top" style="height:210px; object-fit:cover;">
                        <div class="card-body">
                            <div class="d-flex justify-content-between align-items-start"><h5 class="fw-bold mb-1">{{ p.vehicle_title }}</h5><span class="badge bg-success">{{ p.final_price | currency }}</span></div>
                            <div class="font-monospace small text-muted mb-2">VIN: {{ p.vin }} • {{ p.sale_date }}</div>
                            <div class="p-2 bg-light rounded small text-primary fw-semibold mb-2">{{ p.custom_build_summary }}</div>
                            {% if p.payment_plan_type == 'Installments' and p.remaining_balance > 0 %}
                            <div class="p-2 border border-warning rounded bg-warning bg-opacity-10 small">
                                <div class="d-flex justify-content-between">
                                    <span>Monthly Installment: <strong>{{ p.monthly_installment_amount | currency }}/mo</strong></span>
                                    <span>Remaining: <strong class="text-danger">{{ p.remaining_balance | currency }}</strong></span>
                                </div>
                                <div class="mt-1 fw-bold text-dark">
                                    📅 Next Installment Due: <span class="text-danger">{{ p.next_installment_date }}</span>
                                </div>
                            </div>
                            {% endif %}
                        </div>
                    </div>
                </div>
                {% endfor %}
            </div>
            {% else %}
            <div class="alert alert-secondary mb-4">No vehicles purchased yet.</div>
            {% endif %}
        </div>
        {% endif %}

        {% if is_admin %}
        <div class="tab-pane fade show active" id="tab-acc-inventory">
            <h5 class="mb-3">📦 Accessory Inventory & Parts Stock (Per-Car)</h5>
            {% for group in admin_accessories|groupby('car_name') %}
            <h6 class="mt-4 mb-2 fw-bold text-primary border-bottom pb-2">{{ group.grouper }}</h6>
            <div class="table-responsive mb-4">
                <table class="table table-hover align-middle small">
                    <thead class="table-light">
                        <tr><th>Part Name</th><th>Category & Slot</th><th>Unit Price</th><th>Stock Remaining</th><th>Total Sold</th></tr>
                    </thead>
                    <tbody>
                        {% for a in group.list %}
                        <tr class="{% if a.stock_quantity <= 0 %}table-danger text-muted opacity-75{% endif %}">
                            <td class="fw-bold">{{ a.accessory_name }}</td>
                            <td><span class="badge bg-dark">{{ a.part_slot }}</span></td>
                            <td class="fw-semibold">{{ a.price | currency }}</td>
                            <td>
                                {% if a.stock_quantity <= 0 %}
                                    <span class="badge bg-danger">Out of Stock</span>
                                {% elif a.stock_quantity <= 5 %}
                                    <span class="badge bg-warning text-dark">{{ a.stock_quantity }} Low Stock</span>
                                {% else %}
                                    <span class="badge bg-success">{{ a.stock_quantity }} In Stock</span>
                                {% endif %}
                            </td>
                            <td class="fw-bold">{{ a.sold_quantity }}</td>
                        </tr>
                        {% endfor %}
                    </tbody>
                </table>
            </div>
            {% else %}
            <div class="alert alert-secondary">No accessory stock data available.</div>
            {% endfor %}
        </div>

        <div class="tab-pane fade" id="tab-cars-list">
            <h5 class="mb-3">Dealership Lot Inventory & Buyer Assignment</h5>
            <div class="table-responsive">
                <table class="table table-hover align-middle">
                    <thead class="table-light">
                        <tr><th>VIN</th><th>Vehicle</th><th>Base Cost</th><th>Status</th><th>Bought By (User)</th></tr>
                    </thead>
                    <tbody>
                        {% for item in inventory %}
                        <tr>
                            <td class="font-monospace small">{{ item.vin }}</td>
                            <td class="fw-bold">{{ item.manufacture_year }} {{ item.make_name }} {{ item.model_name }}</td>
                            <td class="fw-semibold">{{ item.base_price | currency }}</td>
                            <td><span class="badge badge-{{ (item.status or 'Available') | replace(' ', '-') }}">{{ item.status }}</span></td>
                            <td>
                                {% if item.buyer_name %}<span class="fw-bold text-primary">{{ item.buyer_name }}</span>
                                {% else %}<span class="text-muted small">—</span>{% endif %}
                            </td>
                        </tr>
                        {% endfor %}
                    </tbody>
                </table>
            </div>
        </div>

        <div class="tab-pane fade" id="tab-admin-sales">
            <h5 class="mb-3">Dealership Sales & Installments Ledger</h5>
            <div class="table-responsive">
                <table class="table table-hover align-middle">
                    <thead class="table-light">
                        <tr><th>Sale Date</th><th>Buyer</th><th>Vehicle & Build</th><th>Total Price</th><th>Payment Status</th></tr>
                    </thead>
                    <tbody>
                        {% for s in sales %}
                        <tr>
                            <td>{{ s.sale_date }}</td>
                            <td><strong>{{ s.customer_name }}</strong></td>
                            <td style="max-width:250px;"><span class="fw-bold">{{ s.vehicle_title }}</span><br><small class="text-primary">{{ s.custom_build_summary }}</small></td>
                            <td class="fw-bold">{{ s.final_price | currency }}</td>
                            <td>
                                {% if s.payment_plan_type == 'Paid in Full' or s.remaining_balance <= 0 %}
                                    <span class="badge bg-success">Paid in Full</span>
                                {% else %}
                                    <span class="badge bg-warning text-dark">Installments ({{ s.installments_paid }}/{{ s.total_installments }})</span>
                                {% endif %}
                            </td>
                        </tr>
                        {% endfor %}
                    </tbody>
                </table>
            </div>
        </div>
        {% endif %}
    </div>
</div>

<div class="modal fade" id="recordSaleModal" tabindex="-1">
    <div class="modal-dialog">
        <form method="POST" action="/record_sale" class="modal-content">
            <div class="modal-header bg-success text-white">
                <h5 class="modal-title">Record Vehicle Sale (Full or Installments)</h5>
                <button type="button" class="btn-close btn-close-white" data-bs-dismiss="modal"></button>
            </div>
            <div class="modal-body">
                <div class="mb-3">
                    <label class="form-label">Select Available Vehicle (VIN)</label>
                    <select name="vin" class="form-select" required>
                        {% for v in available_vins %}<option value="{{ v.vin }}">{{ v.vehicle_label }}</option>{% endfor %}
                    </select>
                </div>
                <div class="mb-3">
                    <label class="form-label">Buyer (User Account)</label>
                    <select name="customer_id" class="form-select" required>
                        {% for cu in customer_stats %}<option value="{{ cu.customer_id }}">{{ cu.first_name }} {{ cu.last_name }} (@{{ cu.username }})</option>{% endfor %}
                    </select>
                </div>
                <div class="mb-3"><label class="form-label">Final Sale Price ($)</label><input type="number" step="0.01" name="final_price" class="form-control" required></div>
                <div class="mb-3">
                    <label class="form-label">Equipped Accessories (Hold Ctrl to select multiple to deduct stock)</label>
                    <select name="accessory_ids" class="form-select" multiple size="4">
                        {% for a in accessories %}
                        <option value="{{ a.accessory_id }}" {% if a.stock_quantity <= 0 %}disabled class="text-danger"{% endif %}>
                            {{ a.accessory_name }} {% if a.stock_quantity <= 0 %}(Out of Stock){% endif %}
                        </option>
                        {% endfor %}
                    </select>
                </div>
                <div class="mb-3"><label class="form-label">Custom Build Notes</label><input type="text" name="custom_build_summary" value="Factory Stock Configuration" class="form-control"></div>
                <div class="row g-2 mb-3">
                    <div class="col">
                        <label class="form-label">Payment Method</label>
                        <select name="financing_method" class="form-select" required>
                            <option value="Cash">Cash (Paid in Full)</option>
                            <option value="Financed" selected>Financed (Installments)</option>
                            <option value="Lease">Lease (Installments)</option>
                        </select>
                    </div>
                    <div class="col">
                        <label class="form-label">Installments (If Financed/Lease)</label>
                        <select name="total_installments" class="form-select">
                            <option value="12">12 Months</option>
                            <option value="24">24 Months</option>
                            <option value="36" selected>36 Months</option>
                            <option value="60">60 Months</option>
                        </select>
                    </div>
                </div>
            </div>
            <div class="modal-footer"><button type="submit" class="btn btn-success fw-bold">Complete Sale</button></div>
        </form>
    </div>
</div>

<div class="modal fade" id="finalBuildPreviewModal" tabindex="-1">
    <div class="modal-dialog modal-xl modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg">
            <div class="modal-header bg-dark text-white">
                <div><span class="badge bg-warning text-dark fw-bold mb-1">FINAL BUILD & PAYMENT PLAN</span><h5 class="modal-title fw-bold mb-0" id="modal-final-car-title">Final Customized Vehicle Preview</h5></div>
                <button type="button" class="btn-close btn-close-white" data-bs-dismiss="modal"></button>
            </div>
            <div class="modal-body p-4">
                <div class="row g-4">
                    <div class="col-lg-7">
                        <div class="row g-3 mb-3">
                            <div class="col-md-5">
                                <div class="border rounded-3 overflow-hidden bg-dark position-relative"><span class="badge bg-secondary position-absolute top-0 start-0 m-2">BEFORE</span><img id="modal-stock-photo" src="" referrerpolicy="no-referrer" style="width:100%; height:210px; object-fit:cover;" alt="Stock Car"></div>
                            </div>
                            <div class="col-md-7">
                                <div class="border border-3 border-success rounded-3 overflow-hidden bg-dark position-relative shadow"><span class="badge bg-success position-absolute top-0 start-0 m-2">AFTER</span><img id="modal-final-photo" src="" referrerpolicy="no-referrer" style="width:100%; height:210px; object-fit:cover;" alt="Final Customized Car"></div>
                            </div>
                        </div>
                        <div class="mb-2"><small class="fw-bold text-uppercase text-muted d-block mb-1">Select Preferred Final Build Photo Angle:</small><div id="modal-final-thumbs" class="d-flex gap-2 overflow-auto py-1"></div></div>
                        <div class="p-3 bg-light rounded-3 border mt-2"><div class="fw-bold small text-uppercase text-muted mb-1">Complete Customization Specification:</div><div id="modal-final-mods-badges" class="d-flex flex-wrap gap-2"></div></div>
                    </div>
                    <div class="col-lg-5">
                        <div class="card border-dark h-100">
                            <div class="card-header bg-light fw-bold">Order Summary & Payment Plan</div>
                            <div class="card-body d-flex flex-column justify-content-between">
                                <div>
                                    <div class="d-flex justify-content-between mb-2 pb-2 border-bottom"><span class="text-muted">Base Vehicle MSRP</span><strong id="modal-base-price">$0.00</strong></div>
                                    <div id="modal-itemized-list" class="small mb-3" style="max-height:130px; overflow-y:auto;"></div>
                                </div>
                                <form method="POST" action="/purchase_custom_car" id="purchase-custom-form">
                                    <input type="hidden" name="car_id" id="buy-car-id" value="">
                                    <input type="hidden" name="final_price" id="buy-final-price" value="0">
                                    <input type="hidden" name="custom_build_summary" id="buy-build-summary" value="Factory Stock Configuration">
                                    <input type="hidden" name="selected_photo_url" id="buy-photo-url" value="">
                                    <input type="hidden" name="accessory_ids" id="buy-accessory-ids" value="[]">

                                    <div class="d-flex justify-content-between align-items-center pt-2 border-top mb-3"><span class="fw-bold fs-6">Total Contract Price:</span><span class="fw-bold fs-4 text-success" id="modal-total-price">$0.00</span></div>
                                    <div class="mb-2">
                                        <label class="form-label small fw-bold text-uppercase text-muted mb-1">1. Payment Method</label>
                                        <select name="financing_method" id="select-payment-method" class="form-select" required>
                                            <option value="Cash">Paid in Full (Cash)</option>
                                            <option value="Financed" selected>Monthly Installments</option>
                                        </select>
                                    </div>
                                    <button type="submit" id="btn-buy-custom-car" class="btn btn-success btn-lg w-100 fw-bold">✅ Confirm & Complete Purchase</button>
                                </form>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
<script>
let currentCar = null;
let currentBasePrice = 0;
let activeSlot = 'spoiler';
let partState = {};
let paintConfig = { active: false, color_id: null, hex: '#FFFFFF', name: 'Factory Paint', keyword: '' };
let historyStack = [];
let currentPhotoPool = [];
let currentPhotoIdx = 0;
let currentDisplayedUrl = '';
const PART_SLOTS = ['spoiler', 'wheels', 'bodykit', 'front_lip', 'taillights', 'exhaust', 'roof', 'underglow'];
const PART_SLOT_META = { 'spoiler': { title: '🪽 Rear Wing / Spoiler' }, 'wheels': { title: '⚙️ Wheels & Rims' }, 'bodykit': { title: '🛡️ Widebody & Side Skirts' }, 'front_lip': { title: '⚡ Front Bumper Splitter' }, 'taillights': { title: '🚨 LED Taillights' }, 'exhaust': { title: '🔥 Exhaust System' }, 'roof': { title: '🧳 Roof Rack / Box' }, 'underglow': { title: '✨ Night Underglow' }, 'paint': { title: '🎨 Exterior Paint Color' } };

function initPartState() { PART_SLOTS.forEach(slot => partState[slot] = { selectedAcc: null }); }

function saveHistoryState() {
    historyStack.push({ paintConfig: JSON.parse(JSON.stringify(paintConfig)), partState: JSON.parse(JSON.stringify(partState)), activeSlot: activeSlot });
    const undoBtn = document.getElementById('btn-undo');
    if (undoBtn) undoBtn.disabled = false;
}

function undoLastAction() {
    if (historyStack.length === 0) return;
    const prevState = historyStack.pop();
    paintConfig = prevState.paintConfig; partState = prevState.partState; activeSlot = prevState.activeSlot;
    const undoBtn = document.getElementById('btn-undo');
    if (historyStack.length === 0 && undoBtn) undoBtn.disabled = true;
    updatePriceAndBadges(); selectCarPart(activeSlot); fetchCombinedFinalLookPhoto();
}

function getAllEquippedMods() {
    const kws = [], labels = [], items = [];
    PART_SLOTS.forEach(slot => {
        const st = partState[slot];
        if (st && st.selectedAcc) { kws.push(st.selectedAcc.search_keyword || st.selectedAcc.accessory_name); labels.push(st.selectedAcc.accessory_name); items.push({ slot: slot, acc: st.selectedAcc }); }
    });
    return { kws, labels, items };
}

function replaceCarPhoto(url, captionText) {
    const imgEl = document.getElementById('dynamic-car-photo');
    if (!imgEl || !url) return;
    currentDisplayedUrl = url; imgEl.style.opacity = '0.35'; imgEl.src = url;
    imgEl.onload = () => { imgEl.style.opacity = '1'; };
    imgEl.onerror = () => {
        if (currentPhotoPool.length > 1) {
            currentPhotoIdx = (currentPhotoIdx + 1) % currentPhotoPool.length;
            const nextCandidate = currentPhotoPool[currentPhotoIdx];
            if (nextCandidate !== url) { imgEl.src = nextCandidate; return; }
        }
        if (currentCar && currentCar.image_url) imgEl.src = currentCar.image_url;
        imgEl.style.opacity = '1';
    };
    if (captionText) document.getElementById('hud-look-caption').innerText = captionText;
    const buyPhotoInput = document.getElementById('buy-photo-url');
    if (buyPhotoInput) buyPhotoInput.value = url;
    const modalFinalImg = document.getElementById('modal-final-photo');
    if (modalFinalImg) modalFinalImg.src = url;
    document.querySelectorAll('.thumb-strip-img').forEach(img => { if (img.src === url) img.classList.add('active'); else img.classList.remove('active'); });
}

function renderThumbnailStrip() {
    const strip = document.getElementById('photo-thumbnails-strip');
    const modalStrip = document.getElementById('modal-final-thumbs');
    if (strip) strip.innerHTML = '';
    if (modalStrip) modalStrip.innerHTML = '';
    if (currentPhotoPool.length <= 1) return;
    currentPhotoPool.forEach((url, idx) => {
        [strip, modalStrip].forEach(container => {
            if (!container) return;
            const thumb = document.createElement('img');
            thumb.src = url; thumb.referrerPolicy = 'no-referrer'; thumb.className = 'thumb-strip-img' + (url === currentDisplayedUrl ? ' active' : '');
            thumb.addEventListener('click', () => { currentPhotoIdx = idx; replaceCarPhoto(url, null); });
            container.appendChild(thumb);
        });
    });
}

function highlightActiveThumb(url) {
    document.querySelectorAll('.thumb-strip-img').forEach(img => { if (img.src === url) img.classList.add('active'); else img.classList.remove('active'); });
}

async function fetchCombinedFinalLookPhoto() {
    if (!currentCar) return;
    const equipped = getAllEquippedMods();
    const colorKw = paintConfig.active ? paintConfig.keyword : '';
    const colorLabel = paintConfig.active ? paintConfig.name : '';
    if (equipped.kws.length === 0 && !colorKw) {
        currentPhotoPool = [currentCar.image_url]; currentPhotoIdx = 0;
        replaceCarPhoto(currentCar.image_url, currentCar.display_name + ' — Factory Stock Look'); renderThumbnailStrip();
        document.getElementById('photo-status-text').innerText = 'Showing verified factory stock photo'; return;
    }
    const allLabels = colorLabel ? [colorLabel] : [];
    equipped.labels.forEach(l => allLabels.push(l));
    const statusEl = document.getElementById('photo-status-text');
    statusEl.innerText = '🌐 Searching verified photos...';
    try {
        const params = new URLSearchParams({ car_id: currentCar.car_id, color_kw: colorKw, color_label: colorLabel, mods_kw: equipped.kws.join(' '), mods_label: equipped.labels.join(' + ') });
        const res = await fetch('/api/fetch_custom_photo?' + params.toString());
        const data = await res.json();
        currentPhotoPool = (data.photos && data.photos.length) ? data.photos : [currentCar.image_url];
        currentPhotoIdx = (currentPhotoPool.length > 1 && currentPhotoPool[0] === currentDisplayedUrl) ? 1 : 0;
        replaceCarPhoto(currentPhotoPool[currentPhotoIdx], data.caption); renderThumbnailStrip();
        statusEl.innerText = '🌐 Final Look Loaded: ' + data.caption;
    } catch (err) { statusEl.innerText = 'Showing ' + currentCar.display_name; }
}

function loadCarStudio(carId, skipPhotoFetch) {
    if (!skipPhotoFetch) { historyStack = []; initPartState(); }
    const key = String(carId); currentCar = STUDIO_CARS_MAP[key];
    if (!currentCar) return;
    currentBasePrice = parseFloat(currentCar.base_msrp || 0);
    document.getElementById('hud-body-badge').innerText = currentCar.body_style;
    document.getElementById('hud-car-title').innerText = currentCar.display_name;
    document.getElementById('buy-car-id').value = currentCar.car_id;
    if (!skipPhotoFetch) {
        currentPhotoPool = [currentCar.image_url]; currentPhotoIdx = 0;
        replaceCarPhoto(currentCar.image_url, currentCar.display_name + ' — Factory Stock Look'); renderThumbnailStrip();
        document.getElementById('photo-status-text').innerText = 'Showing verified factory stock photo';
    }
    const swatchContainer = document.getElementById('color-swatches-container');
    if (swatchContainer) {
        swatchContainer.innerHTML = '';
        if (!skipPhotoFetch) { paintConfig.active = false; document.getElementById('selected-color-name').innerText = 'Factory Paint'; }
        STUDIO_COLORS_LIST.forEach(col => {
            const swatch = document.createElement('div');
            swatch.className = 'color-swatch' + (paintConfig.color_id == col.color_id ? ' active' : '');
            swatch.style.backgroundColor = col.hex_code; swatch.title = col.color_name + ' (' + col.finish_type + ')';
            swatch.addEventListener('click', () => {
                saveHistoryState();
                document.querySelectorAll('.color-swatch').forEach(s => s.classList.remove('active')); swatch.classList.add('active');
                paintConfig.active = true; paintConfig.color_id = col.color_id; paintConfig.hex = col.hex_code; paintConfig.name = col.color_name; paintConfig.keyword = col.search_keyword;
                document.getElementById('selected-color-name').innerText = paintConfig.name;
                fetchCombinedFinalLookPhoto(); updatePriceAndBadges();
            });
            swatchContainer.appendChild(swatch);
        });
    }
    if (!skipPhotoFetch) { updatePriceAndBadges(); selectCarPart(activeSlot); }
}

function selectCarPart(slot) {
    activeSlot = slot;
    document.querySelectorAll('.part-tab-btn').forEach(btn => btn.classList.remove('active'));
    const activeBtn = document.getElementById('btn-slot-' + slot);
    if (activeBtn) activeBtn.classList.add('active');
    document.getElementById('inspector-part-title').innerText = PART_SLOT_META[slot].title;
    if (slot === 'paint') { document.getElementById('inspector-paint-panel').style.display = 'block'; document.getElementById('inspector-part-panel').style.display = 'none'; return; }
    document.getElementById('inspector-paint-panel').style.display = 'none'; document.getElementById('inspector-part-panel').style.display = 'block';
    
    const st = partState[slot] || { selectedAcc: null };
    const options = STUDIO_ACCESSORIES_LIST.filter(a => a.part_slot === slot);
    const listEl = document.getElementById('part-style-options-list');
    listEl.innerHTML = '';
    
    const stockCard = document.createElement('div');
    stockCard.className = 'style-option-card d-flex justify-content-between align-items-center' + (!st.selectedAcc ? ' active' : '');
    stockCard.innerHTML = '<div><div class="fw-bold">Factory Stock (Unmodified)</div><small class="text-muted">Standard factory part</small></div><span class="badge bg-secondary">$0</span>';
    stockCard.addEventListener('click', () => { saveHistoryState(); partState[slot].selectedAcc = null; fetchCombinedFinalLookPhoto(); updatePriceAndBadges(); selectCarPart(slot); });
    listEl.appendChild(stockCard);

    const currentCarStock = CAR_ACC_STOCK[currentCar.car_id] || {};

    options.forEach(acc => {
        const stockQty = currentCarStock[acc.accessory_id] || 0;
        const isOutOfStock = stockQty <= 0;
        const isSel = st.selectedAcc && st.selectedAcc.accessory_id === acc.accessory_id;
        
        const card = document.createElement('div');
        card.className = 'style-option-card d-flex justify-content-between align-items-center' + (isSel ? ' active' : '') + (isOutOfStock ? ' opacity-50 bg-light' : '');
        
        let stockBadge = isOutOfStock 
            ? '<span class="badge bg-danger fs-6">Out of Stock</span>'
            : '<span class="badge bg-success fs-6">+$' + parseFloat(acc.price).toLocaleString() + '</span>';
            
        card.innerHTML = '<div><div class="fw-bold">' + acc.accessory_name + '</div><small class="' + (isOutOfStock ? 'text-danger' : 'text-primary') + ' fw-semibold">' + (isOutOfStock ? 'Currently Unavailable' : 'Adds to final build') + '</small></div>' + stockBadge;
        
        if (!isOutOfStock) {
            card.addEventListener('click', () => { saveHistoryState(); partState[slot].selectedAcc = acc; fetchCombinedFinalLookPhoto(); updatePriceAndBadges(); selectCarPart(slot); });
        } else {
            card.addEventListener('click', () => { alert('ERROR: The accessory "' + acc.accessory_name + '" is currently out of stock and cannot be selected.'); });
        }
        listEl.appendChild(card);
    });
}

function updatePriceAndBadges() {
    let accTotal = 0; const equipped = [];
    PART_SLOTS.forEach(slot => {
        const st = partState[slot]; const btn = document.getElementById('btn-slot-' + slot);
        if (st && st.selectedAcc) { accTotal += parseFloat(st.selectedAcc.price); equipped.push({ slot: slot, acc: st.selectedAcc }); if (btn) btn.classList.add('has-mod'); } 
        else { if (btn) btn.classList.remove('has-mod'); }
    });
    const paintBtn = document.getElementById('btn-slot-paint');
    if (paintBtn) { if (paintConfig.active) paintBtn.classList.add('has-mod'); else paintBtn.classList.remove('has-mod'); }
    const total = currentBasePrice + accTotal;
    document.getElementById('hud-total-price').innerText = '$' + total.toLocaleString('en-US', { minimumFractionDigits: 2 });
    document.getElementById('hud-mods-count').innerText = (equipped.length || paintConfig.active) ? 'Custom Configuration (+$' + accTotal.toLocaleString() + ')' : 'Factory Stock Configuration';

    const badgeBox = document.getElementById('equipped-summary-badges');
    badgeBox.innerHTML = '';
    if (equipped.length === 0 && !paintConfig.active) { badgeBox.innerHTML = '<span class="text-muted small">No customizations equipped yet.</span>'; return; }
    if (paintConfig.active) {
        const pBadge = document.createElement('span'); pBadge.className = 'badge bg-white text-dark border border-primary p-2 d-inline-flex align-items-center gap-2'; pBadge.style.cursor = 'pointer';
        pBadge.innerHTML = '<span style="width:12px;height:12px;border-radius:50%;display:inline-block;border:1px solid #333;background:' + paintConfig.hex + '"></span><strong>Paint: ' + paintConfig.name + '</strong>';
        pBadge.addEventListener('click', () => selectCarPart('paint')); badgeBox.appendChild(pBadge);
    }
    equipped.forEach(item => {
        const b = document.createElement('span'); b.className = 'badge bg-white text-dark border border-success p-2 d-inline-flex align-items-center gap-2'; b.style.cursor = 'pointer';
        b.innerHTML = '<strong>' + item.acc.accessory_name + '</strong><span class="text-success fw-bold">+$' + parseFloat(item.acc.price).toLocaleString() + '</span>';
        b.addEventListener('click', () => selectCarPart(item.slot)); badgeBox.appendChild(b);
    });
}

function prepareCustomPurchaseForm() {
    let accTotal = 0; const partsText = []; const accIds = [];
    if (paintConfig.active) partsText.push('Paint: ' + paintConfig.name);
    PART_SLOTS.forEach(slot => {
        const st = partState[slot];
        if (st && st.selectedAcc) { accTotal += parseFloat(st.selectedAcc.price); partsText.push(st.selectedAcc.accessory_name); accIds.push(st.selectedAcc.accessory_id); }
    });
    document.getElementById('buy-final-price').value = (currentBasePrice + accTotal).toFixed(2);
    document.getElementById('buy-build-summary').value = partsText.length ? partsText.join(' | ') : 'Factory Stock Configuration';
    document.getElementById('buy-accessory-ids').value = JSON.stringify(accIds);
}

function openFinalBuildPreviewModal() {
    if (!currentCar) return;
    prepareCustomPurchaseForm();
    let accTotal = 0; PART_SLOTS.forEach(slot => { if (partState[slot] && partState[slot].selectedAcc) accTotal += parseFloat(partState[slot].selectedAcc.price); });
    document.getElementById('modal-final-car-title').innerText = 'Final Build Preview: ' + currentCar.display_name;
    document.getElementById('modal-stock-photo').src = currentCar.image_url;
    document.getElementById('modal-final-photo').src = currentDisplayedUrl || currentCar.image_url;
    document.getElementById('modal-base-price').innerText = '$' + currentBasePrice.toLocaleString('en-US', { minimumFractionDigits: 2 });
    document.getElementById('modal-total-price').innerText = '$' + (currentBasePrice + accTotal).toLocaleString('en-US', { minimumFractionDigits: 2 });
    
    const itemBox = document.getElementById('modal-itemized-list');
    itemBox.innerHTML = '';
    if (paintConfig.active) itemBox.innerHTML += '<div class="d-flex justify-content-between py-1 border-bottom"><span>🎨 Paint: <strong>' + paintConfig.name + '</strong></span><span class="text-success fw-bold">Included</span></div>';
    PART_SLOTS.forEach(slot => {
        if (partState[slot] && partState[slot].selectedAcc) {
            itemBox.innerHTML += '<div class="d-flex justify-content-between py-1 border-bottom"><span>' + partState[slot].selectedAcc.accessory_name + '</span><span class="text-success fw-bold">+$' + parseFloat(partState[slot].selectedAcc.price).toLocaleString() + '</span></div>';
        }
    });
    renderThumbnailStrip();
    bootstrap.Modal.getOrCreateInstance(document.getElementById('finalBuildPreviewModal')).show();
}

async function saveCurrentBuild() {
    if (!currentCar) return;
    const accIds = [];
    PART_SLOTS.forEach(slot => { if (partState[slot] && partState[slot].selectedAcc) accIds.push(partState[slot].selectedAcc.accessory_id); });
    try {
        const res = await fetch('/api/save_build', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ car_id: currentCar.car_id, paint_color_id: paintConfig.active ? paintConfig.color_id : null, accessories: accIds }) });
        const data = await res.json();
        if (data.success) { alert('Build saved successfully!'); window.location.reload(); }
    } catch(err) { alert('Failed to save build.'); }
}

function resumeSavedBuild(carId, paintId, accessoriesJsonStr) {
    const studioTabBtn = document.getElementById('nav-btn-studio');
    if (studioTabBtn) bootstrap.Tab.getOrCreateInstance(studioTabBtn).show();
    const selectEl = document.getElementById('select-studio-car');
    if (selectEl) selectEl.value = String(carId);
    loadCarStudio(carId, true);
    if (paintId) {
        const col = STUDIO_COLORS_LIST.find(c => c.color_id == paintId);
        if (col) {
            paintConfig.active = true; paintConfig.color_id = col.color_id; paintConfig.hex = col.hex_code; paintConfig.name = col.color_name; paintConfig.keyword = col.search_keyword;
        }
    }
    if (accessoriesJsonStr) {
        try {
            JSON.parse(accessoriesJsonStr).forEach(id => {
                const acc = STUDIO_ACCESSORIES_LIST.find(a => a.accessory_id == id);
                if (acc && acc.part_slot) partState[acc.part_slot].selectedAcc = acc;
            });
        } catch(e) {}
    }
    historyStack = []; const undoBtn = document.getElementById('btn-undo'); if (undoBtn) undoBtn.disabled = true;
    updatePriceAndBadges(); selectCarPart('paint'); fetchCombinedFinalLookPhoto();
}

(function initStudioNow() {
    const studioExists = document.getElementById('tab-studio');
    if (!studioExists) return;

    document.querySelectorAll('.part-tab-btn').forEach(btn => btn.addEventListener('click', () => { const slot = btn.getAttribute('data-slot'); if (slot) selectCarPart(slot); }));
    const carSelect = document.getElementById('select-studio-car');
    if (carSelect) carSelect.addEventListener('change', () => loadCarStudio(carSelect.value));
    const btnRenderCombined = document.getElementById('btn-render-combined-look');
    if (btnRenderCombined) btnRenderCombined.addEventListener('click', fetchCombinedFinalLookPhoto);
    const btnCycle = document.getElementById('btn-cycle-photo');
    if (btnCycle) btnCycle.addEventListener('click', () => {
        if (!currentPhotoPool.length) return;
        currentPhotoIdx = (currentPhotoIdx + 1) % currentPhotoPool.length;
        replaceCarPhoto(currentPhotoPool[currentPhotoIdx], null);
    });
    const btnStock = document.getElementById('btn-stock-photo');
    if (btnStock) btnStock.addEventListener('click', () => {
        if (currentCar) replaceCarPhoto(currentCar.image_url, currentCar.display_name + ' — Factory Stock Look');
    });
    const btnResetAll = document.getElementById('btn-reset-all');
    if (btnResetAll) btnResetAll.addEventListener('click', () => {
        saveHistoryState(); initPartState(); paintConfig.active = false; document.querySelectorAll('.color-swatch').forEach(s => s.classList.remove('active'));
        currentPhotoPool = currentCar ? [currentCar.image_url] : []; currentPhotoIdx = 0;
        if (currentCar) replaceCarPhoto(currentCar.image_url, currentCar.display_name + ' — Factory Stock Look');
        renderThumbnailStrip(); updatePriceAndBadges(); selectCarPart(activeSlot);
    });
    const btnResetPaint = document.getElementById('btn-reset-paint');
    if (btnResetPaint) btnResetPaint.addEventListener('click', () => {
        saveHistoryState(); paintConfig.active = false; document.querySelectorAll('.color-swatch').forEach(s => s.classList.remove('active'));
        fetchCombinedFinalLookPhoto(); updatePriceAndBadges();
    });
    const btnOpenPreview = document.getElementById('btn-open-final-preview');
    if (btnOpenPreview) btnOpenPreview.addEventListener('click', openFinalBuildPreviewModal);
    
    document.querySelectorAll('.btn-jump-studio').forEach(btn => {
        btn.addEventListener('click', () => {
            const cid = btn.getAttribute('data-car-id');
            if (carSelect) carSelect.value = String(cid);
            const studioTabBtn = document.getElementById('nav-btn-studio');
            if (studioTabBtn) bootstrap.Tab.getOrCreateInstance(studioTabBtn).show();
            loadCarStudio(cid);
        });
    });

    if (carSelect && carSelect.value) loadCarStudio(carSelect.value);
})();
</script>
</body>
</html>
"""

@app.route("/login", methods=["GET", "POST"])
def login():
    if request.method == "POST":
        username = request.form.get("username", "").strip()
        password = request.form.get("password", "").strip()
        admins = query_db("SELECT * FROM admins WHERE username = %s AND password = %s", (username, password))
        if admins:
            adm = admins[0]
            session["role"] = "admin"
            session["user_id"] = adm["admin_id"]
            session["username"] = adm["username"]
            session["full_name"] = adm["full_name"]
            session.permanent = True
            return redirect(url_for("index"))
        customers = query_db("SELECT * FROM customers WHERE username = %s AND password = %s", (username, password))
        if customers:
            cu = customers[0]
            session["role"] = "customer"
            session["user_id"] = cu["customer_id"]
            session["username"] = cu["username"]
            session["full_name"] = f"{cu['first_name']} {cu['last_name']}"
            session.permanent = True
            return redirect(url_for("index"))
        flash("Invalid username or password.", "danger")
    return render_template_string(LOGIN_HTML)

@app.route("/register_user", methods=["POST"])
def register_user():
    try:
        uname = request.form["username"].strip()
        query_db("INSERT INTO customers (username, password, first_name, last_name, email, phone, address) VALUES (%s, %s, %s, %s, %s, %s, %s)",
                 (uname, request.form["password"].strip(), request.form["first_name"].strip(), request.form["last_name"].strip(), request.form["email"].strip(), request.form["phone"].strip(), request.form.get("address", "")), fetch=False)
        cu = query_db("SELECT * FROM customers WHERE username = %s", (uname,))[0]
        session["role"] = "customer"
        session["user_id"] = cu["customer_id"]
        session["username"] = cu["username"]
        session["full_name"] = f"{cu['first_name']} {cu['last_name']}"
        session.permanent = True
        return redirect(url_for("index"))
    except mysql.connector.errors.IntegrityError as e:
        error_msg = str(e).lower()
        if "email" in error_msg: flash("Registration failed: Email already in use.", "danger")
        elif "username" in error_msg: flash("Registration failed: Username already taken.", "danger")
        else: flash("Registration failed: Duplicate info.", "danger")
        return redirect(url_for("login"))
    except Exception:
        flash("User Registration Error.", "danger")
        return redirect(url_for("login"))

@app.route("/register_admin", methods=["POST"])
def register_admin():
    try:
        uname = request.form["username"].strip()
        query_db("INSERT INTO admins (username, password, full_name, email) VALUES (%s, %s, %s, %s)",
                 (uname, request.form["password"].strip(), request.form["full_name"].strip(), request.form["email"].strip()), fetch=False)
        adm = query_db("SELECT * FROM admins WHERE username = %s", (uname,))[0]
        session["role"] = "admin"
        session["user_id"] = adm["admin_id"]
        session["username"] = adm["username"]
        session["full_name"] = adm["full_name"]
        session.permanent = True
        return redirect(url_for("index"))
    except mysql.connector.errors.IntegrityError as e:
        error_msg = str(e).lower()
        if "email" in error_msg: flash("Registration failed: Email already registered to an admin.", "danger")
        elif "username" in error_msg: flash("Registration failed: Username already taken.", "danger")
        else: flash("Admin Registration failed: Duplicate info.", "danger")
        return redirect(url_for("login"))
    except Exception:
        flash("Admin Registration Error.", "danger")
        return redirect(url_for("login"))

@app.route("/logout")
def logout():
    session.clear()
    return redirect(url_for("login"))

@app.route("/api/fetch_custom_photo")
@login_required
def api_fetch_custom_photo():
    car_id = int(request.args.get("car_id", 1))
    color_kw = request.args.get("color_kw", "").strip()
    color_label = request.args.get("color_label", "").strip()
    mods_kw = request.args.get("mods_kw", "").strip()
    mods_label = request.args.get("mods_label", "").strip()

    car = query_db("SELECT * FROM vw_3d_studio_cars WHERE car_id = %s", (car_id,))[0]
    details = [d for d in [color_label, mods_label] if d]
    caption = f"{car['display_name']} — {' + '.join(details)}" if details else f"{car['display_name']} — Factory Stock Look"

    sig = f"{car_id}:{color_kw}:{mods_kw}".lower()[:240]
    if sig in PHOTO_SEARCH_CACHE and PHOTO_SEARCH_CACHE[sig]: return jsonify({"photos": PHOTO_SEARCH_CACHE[sig], "caption": caption})

    cached_rows = query_db("SELECT image_url FROM car_look_images WHERE car_id = %s AND search_signature = %s", (car_id, sig))
    valid_cached = [r["image_url"] for r in cached_rows if r["image_url"] != car["image_url"]]
    if valid_cached:
        PHOTO_SEARCH_CACHE[sig] = valid_cached
        return jsonify({"photos": valid_cached, "caption": caption})

    mods_list = [m for m in mods_kw.split(" ") if m]
    photos = fetch_combined_build_photos(car["make_name"], car["model_name"], car["manufacture_year"], color_kw, mods_list, car["image_url"])
    if photos:
        PHOTO_SEARCH_CACHE[sig] = photos
        for u in photos[:6]:
            try: query_db("INSERT INTO car_look_images (car_id, search_signature, image_url, caption) VALUES (%s, %s, %s, %s)", (car_id, sig, u, caption[:250]), fetch=False)
            except Exception: pass
    else: photos = [car["image_url"]]

    return jsonify({"photos": photos, "caption": caption})

@app.route("/api/save_build", methods=["POST"])
@login_required
def api_save_build():
    if session.get("role") != "customer": return jsonify({"error": "Only customers can save builds"}), 403
    data = request.get_json()
    try:
        query_db("INSERT INTO saved_builds (customer_id, car_id, paint_color_id, accessories_json) VALUES (%s, %s, %s, %s)",
                 (session["user_id"], data["car_id"], data.get("paint_color_id"), json.dumps(data.get("accessories", []))), fetch=False)
        return jsonify({"success": True})
    except Exception as e: return jsonify({"error": str(e)}), 500

@app.route("/api/delete_build/<int:build_id>", methods=["POST"])
@login_required
def delete_build(build_id):
    if session.get("role") != "customer": return redirect(url_for("index"))
    query_db("DELETE FROM saved_builds WHERE build_id = %s AND customer_id = %s", (build_id, session["user_id"]), fetch=False)
    flash("Saved design deleted.", "success")
    return redirect(url_for("index"))

@app.route("/")
@login_required
def index():
    is_admin = (session.get("role") == "admin")
    studio_cars = query_db("SELECT * FROM vw_3d_studio_cars")
    colors = DEFAULT_COLORS
    accessories = query_db("SELECT * FROM accessories WHERE part_slot != 'interior' ORDER BY price ASC")
    
    oos_accs = [a["accessory_name"] for a in accessories if int(a.get("stock_quantity", 0)) <= 0]
    
    car_acc_stock = {}
    for r in query_db("SELECT car_id, accessory_id, stock_quantity FROM car_accessories"):
        cid, aid = str(r["car_id"]), str(r["accessory_id"])
        if cid not in car_acc_stock: car_acc_stock[cid] = {}
        car_acc_stock[cid][aid] = r["stock_quantity"]
    
    for c in studio_cars:
        try: c['features_list'] = json.loads(c.get('features_json') or '[]')
        except Exception: c['features_list'] = []
            
    cars_map = {str(c["car_id"]): c for c in studio_cars}

    if is_admin:
        kpi = query_db("SELECT (SELECT COUNT(*) FROM inventory WHERE status = 'Available') AS available_cars, (SELECT COUNT(*) FROM sales) AS total_sold, (SELECT COALESCE(SUM(final_price), 0) FROM sales) AS total_revenue, (SELECT COALESCE(SUM(amount_paid), 0) FROM sales) AS total_collected, (SELECT COALESCE(SUM(remaining_balance), 0) FROM sales) AS pending_installments, (SELECT COALESCE(SUM(s.final_price - i.base_price), 0) FROM sales s JOIN inventory i ON s.vin = i.vin) AS total_profit")[0]
        inventory = query_db("SELECT * FROM vw_live_inventory ORDER BY FIELD(status, 'Available', 'Reserved', 'In Transit', 'Sold'), days_on_lot DESC")
        sales = query_db("SELECT * FROM vw_sales_ledger ORDER BY sale_date DESC, sale_id DESC")
        admin_accessories = query_db("SELECT * FROM vw_car_accessory_inventory")
        available_vins = query_db("SELECT vin, CONCAT(manufacture_year, ' ', make_name, ' ', model_name, ' [', vin, '] ($', base_price, ')') AS vehicle_label FROM vw_live_inventory WHERE status IN ('Available', 'Reserved')")
        customer_stats = query_db("SELECT * FROM vw_customer_stats ORDER BY total_contract_value DESC")
        
        my_purchases = []
        my_saved_builds = []
    else:
        kpi = None
        inventory = []
        sales = []
        admin_accessories = []
        available_vins = []
        customer_stats = []
        my_purchases = query_db("SELECT * FROM vw_sales_ledger WHERE customer_id = %s ORDER BY sale_date DESC, sale_id DESC", (session["user_id"],))
        my_saved_builds = query_db("SELECT sb.build_id, sb.car_id, sb.paint_color_id, sb.accessories_json, sb.saved_at, c.manufacture_year, ma.make_name, mo.model_name, col.color_name, col.hex_code FROM saved_builds sb JOIN cars c ON sb.car_id = c.car_id JOIN models mo ON c.model_id = mo.model_id JOIN makes ma ON mo.make_id = ma.make_id LEFT JOIN colors col ON sb.paint_color_id = col.color_id WHERE sb.customer_id = %s ORDER BY sb.saved_at DESC", (session["user_id"],))

    return render_template_string(PORTAL_HTML, is_admin=is_admin, kpi=kpi, studio_cars=studio_cars, studio_cars_json=json.dumps(cars_map), colors_json=json.dumps(colors), accessories_json=json.dumps(accessories), car_acc_stock_json=json.dumps(car_acc_stock), inventory=inventory, sales=sales, admin_accessories=admin_accessories, available_vins=available_vins, customer_stats=customer_stats, accessories=accessories, my_purchases=my_purchases, my_saved_builds=my_saved_builds, oos_accs=oos_accs)

def compute_installment_fields(final_price, financing_method, raw_months):
    if financing_method == "Cash":
        return ("Paid in Full", 1, 1, final_price, final_price, 0.0, None)
    months = max(2, int(raw_months or 36))
    monthly_emi = round(final_price / months, 2)
    amount_paid = monthly_emi
    remaining = round(final_price - amount_paid, 2)
    next_due = date.today() + timedelta(days=30)
    return ("Installments", months, 1, monthly_emi, amount_paid, remaining, next_due)

@app.route("/purchase_custom_car", methods=["POST"])
@login_required
def purchase_custom_car():
    try:
        car_id = int(request.form["car_id"])
        final_price = float(request.form["final_price"])
        financing_method = request.form["financing_method"]
        raw_months = request.form.get("total_installments", 36)
        custom_summary = request.form.get("custom_build_summary", "Factory Stock Configuration")
        photo_url = request.form.get("selected_photo_url") or ""
        
        acc_ids_str = request.form.get("accessory_ids", "[]")
        try:
            acc_ids = json.loads(acc_ids_str)
            acc_ids_csv = ",".join(map(str, acc_ids))
        except: acc_ids_csv = ""

        customer_id = session["user_id"] if session.get("role") == "customer" else 1

        avail = query_db("SELECT vin FROM inventory WHERE car_id = %s AND status = 'Available' LIMIT 1", (car_id,))
        if avail: vin = avail[0]["vin"]
        else:
            car_info = query_db("SELECT base_msrp FROM cars WHERE car_id = %s", (car_id,))[0]
            vin = f"CUST{car_id:02d}{random.randint(10000000000, 99999999999)}"[:17]
            query_db("INSERT INTO inventory (vin, car_id, color_id, base_price, status, arrival_date) VALUES (%s, %s, 1, %s, 'Available', %s)", (vin, car_id, car_info["base_msrp"], date.today()), fetch=False)

        plan_type, tot_inst, paid_inst, emi, amt_paid, rem_bal, next_due = compute_installment_fields(final_price, financing_method, raw_months)
        
        query_db(
            "CALL sp_process_sale_with_savepoint(%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s)",
            (vin, car_id, customer_id, final_price, financing_method, plan_type, tot_inst, paid_inst, emi, amt_paid, rem_bal, next_due, custom_summary, photo_url, acc_ids_csv),
            fetch=False, is_proc=True
        )

        flash(f"Purchase complete! Vehicle [VIN: {vin}] has been added to your garage.", "success")
    except Exception as e: flash(f"Purchase Error: {e}", "danger")
    return redirect(url_for("index"))

@app.route("/record_sale", methods=["POST"])
@admin_required
def record_sale():
    try:
        vin = request.form["vin"]
        final_price = float(request.form["final_price"])
        financing_method = request.form["financing_method"]
        raw_months = request.form.get("total_installments", 36)
        custom_summary = request.form.get("custom_build_summary", "Factory Stock Configuration")
        
        acc_ids_list = request.form.getlist("accessory_ids")
        acc_ids_csv = ",".join(acc_ids_list)

        inv_row = query_db("SELECT car_id FROM inventory WHERE vin = %s", (vin,))
        car_id = inv_row[0]["car_id"] if inv_row else 1

        plan_type, tot_inst, paid_inst, emi, amt_paid, rem_bal, next_due = compute_installment_fields(
            final_price, financing_method, raw_months
        )

        query_db(
            "CALL sp_process_sale_with_savepoint(%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s)",
            (vin, car_id, request.form["customer_id"], final_price, financing_method, plan_type, tot_inst, paid_inst, emi, amt_paid, rem_bal, next_due, custom_summary, None, acc_ids_csv),
            fetch=False, is_proc=True
        )

        flash("Vehicle sale and payment plan recorded.", "success")
    except Exception as e:
        flash(f"Error recording sale: {e}", "danger")
    return redirect(url_for("index"))

@app.route("/record_installment_payment", methods=["POST"])
@admin_required
def record_installment_payment():
    try:
        sale_id = int(request.form["sale_id"])
        rows = query_db("SELECT * FROM sales WHERE sale_id = %s", (sale_id,))
        if rows:
            s = rows[0]
            new_paid_count = s["installments_paid"] + 1
            if new_paid_count >= s["total_installments"]:
                query_db("UPDATE sales SET installments_paid=total_installments, payment_plan_type='Paid in Full', amount_paid=final_price, remaining_balance=0, next_installment_date=NULL WHERE sale_id=%s", (sale_id,), fetch=False)
                flash(f"Final installment logged for Sale #{sale_id}! Vehicle is now Paid in Full.", "success")
            else:
                new_amt_paid = round(float(s["amount_paid"]) + float(s["monthly_installment_amount"]), 2)
                new_rem_bal = max(0.0, round(float(s["final_price"]) - new_amt_paid, 2))
                curr_due = date.fromisoformat(s["next_installment_date"]) if s.get("next_installment_date") else date.today()
                query_db("UPDATE sales SET installments_paid=%s, amount_paid=%s, remaining_balance=%s, next_installment_date=%s WHERE sale_id=%s",
                         (new_paid_count, new_amt_paid, new_rem_bal, curr_due + timedelta(days=30), sale_id), fetch=False)
                flash(f"Installment recorded!", "success")
    except Exception:
        flash("Installment Update Error.", "danger")
    return redirect(url_for("index"))

@app.route("/add_inventory", methods=["POST"])
@admin_required
def add_inventory():
    try:
        query_db("INSERT INTO inventory (vin, car_id, color_id, base_price, status, arrival_date) VALUES (%s, %s, %s, %s, %s, %s)",
                 (request.form["vin"], request.form["car_id"], request.form["color_id"], request.form["base_price"], request.form["status"], date.today()), fetch=False)
        flash("New vehicle added to lot inventory.", "success")
    except Exception:
        flash("Error adding vehicle to inventory.", "danger")
    return redirect(url_for("index"))

if __name__ == "__main__":
    bootstrap_database()
    app.run(debug=True, port=5000)