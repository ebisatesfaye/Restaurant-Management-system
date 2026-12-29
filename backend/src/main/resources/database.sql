-- Restaurant Management System (Group 3)
-- Complete MySQL Schema and Sample Data

CREATE DATABASE IF NOT EXISTS restaurant_management
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE restaurant_management;

-- 1. Users Table
CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role ENUM('ADMIN', 'MANAGER', 'CUSTOMER') NOT NULL DEFAULT 'CUSTOMER',
    phone VARCHAR(40) DEFAULT NULL,
    address VARCHAR(255) DEFAULT NULL,
    bio TEXT DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_users_role (role)
) ENGINE=InnoDB;

-- 2. Restaurants Table
CREATE TABLE IF NOT EXISTS restaurants (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    address VARCHAR(255) NOT NULL,
    phone VARCHAR(40) NOT NULL,
    opening_time TIME NOT NULL,
    closing_time TIME NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurants_name (name)
) ENGINE=InnoDB;

-- 3. Menu Categories Table
CREATE TABLE IF NOT EXISTS menu_categories (
    id INT AUTO_INCREMENT PRIMARY KEY,
    restaurant_id INT NOT NULL,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    CONSTRAINT fk_categories_restaurant
        FOREIGN KEY (restaurant_id) REFERENCES restaurants(id) ON DELETE CASCADE,
    UNIQUE KEY uk_category_restaurant_name (restaurant_id, name),
    INDEX idx_categories_restaurant (restaurant_id)
) ENGINE=InnoDB;

-- 4. Menu Items Table
CREATE TABLE IF NOT EXISTS menu_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    category_id INT NOT NULL,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    price DECIMAL(10, 2) NOT NULL,
    availability TINYINT(1) NOT NULL DEFAULT 1,
    CONSTRAINT fk_items_category
        FOREIGN KEY (category_id) REFERENCES menu_categories(id) ON DELETE CASCADE,
    INDEX idx_items_category (category_id),
    INDEX idx_items_availability (availability)
) ENGINE=InnoDB;

-- 5. Reservations Table
CREATE TABLE IF NOT EXISTS reservations (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    restaurant_id INT NOT NULL,
    reservation_date DATE NOT NULL,
    reservation_time TIME NOT NULL,
    number_of_guests INT NOT NULL,
    status ENUM('PENDING', 'CONFIRMED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reservations_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_reservations_restaurant
        FOREIGN KEY (restaurant_id) REFERENCES restaurants(id) ON DELETE CASCADE,
    INDEX idx_reservations_user (user_id),
    INDEX idx_reservations_restaurant (restaurant_id),
    INDEX idx_reservations_status (status),
    INDEX idx_reservations_date (reservation_date)
) ENGINE=InnoDB;

-- 6. Reviews Table
CREATE TABLE IF NOT EXISTS reviews (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    restaurant_id INT NOT NULL,
    rating TINYINT NOT NULL,
    comment TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT fk_reviews_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_reviews_restaurant
        FOREIGN KEY (restaurant_id) REFERENCES restaurants(id) ON DELETE CASCADE,
    INDEX idx_reviews_restaurant (restaurant_id),
    INDEX idx_reviews_user (user_id)
) ENGINE=InnoDB;

-- ============================================================
-- Sample Data (Idempotent Inserts)
-- Passwords (hashed with PBKDF2WithHmacSHA256, 65536 iterations):
--   admin@restaurant.com    -> Admin@123
--   manager@restaurant.com  -> Manager@123
--   abebe@customer.com      -> Customer@123
--   sara@customer.com       -> Customer@123
-- ============================================================

INSERT IGNORE INTO users (id, full_name, email, password, role) VALUES
(1, 'System Administrator', 'admin@restaurant.com', 'PBKDF2$65536$BFVuvnHbWO8NsZA4a6WhRQ==$Y4/9XywLcX4bVJfDjmwjyJ6tEQdIHA6+Q92nTniImts=', 'ADMIN'),
(2, 'Dawit Bekele', 'manager@restaurant.com', 'PBKDF2$65536$n5QPV3VVacuAdl4vkp3C6w==$IIcwdXLMCMkpBciFSylS6NPAfZl7axhMneN/PFO7dNE=', 'MANAGER'),
(3, 'Abebe Bikila', 'abebe@customer.com', 'PBKDF2$65536$P7hH+ZoGMgD65jHnJvzebg==$E62wHXWobZDcM7eP67WcXqIHS6hXKV03zHT4ykVRTkQ=', 'CUSTOMER'),
(4, 'Sara Mohammed', 'sara@customer.com', 'PBKDF2$65536$IeE09//lfZrqrJKYVU1Q6A==$hrVb0RsgI6Ax0PpXKsDgCBHmpijEg9Zx4OcdxdfdUdY=', 'CUSTOMER');

INSERT IGNORE INTO restaurants (id, name, description, address, phone, opening_time, closing_time) VALUES
(1, 'Abyssinia Heritage Kitchen', 'Authentic Ethiopian platters, freshly roasted coffee ceremonies, and warm evening hospitality.', 'Bole Medhanialem Road 42, Addis Ababa', '+251-11-662-4100', '08:00:00', '22:30:00'),
(2, 'Blue Nile Terrace Grill', 'Lakeside-inspired grilled fish, herb-seasoned steaks, and panoramic terrace dining.', 'Kazanchis Business District 15, Addis Ababa', '+251-11-551-8820', '11:00:00', '23:00:00'),
(3, 'Lalibela Garden Bistro', 'Fresh seasonal salads, wood-fired flatbreads, and handmade pasta in a garden courtyard.', 'Piazza Churchill Avenue 8, Addis Ababa', '+251-11-123-7740', '09:00:00', '21:30:00');

INSERT IGNORE INTO menu_categories (id, restaurant_id, name, description) VALUES
(1, 1, 'Traditional Platters', 'Signature communal injera platters prepared daily'),
(2, 1, 'Hot & Cold Beverages', 'Fresh juices, spiced tea, and roasted Ethiopian coffee'),
(3, 2, 'Charcoal Grill', 'Prime cuts and lake fish grilled over acacia charcoal'),
(4, 2, 'Desserts', 'Light sweets and fruit tarts to finish your meal'),
(5, 3, 'Artisan Flatbreads', 'Stone-baked flatbreads with fresh herbs and cheeses'),
(6, 3, 'Pasta & Bowls', 'Handmade pasta and fresh harvest bowls');

INSERT IGNORE INTO menu_items (id, category_id, name, description, price, availability) VALUES
(1, 1, 'Beyaynetu Special', 'Colorful vegan platter with lentils, split peas, collard greens, and beets on teff injera.', 14.50, 1),
(2, 1, 'Doro Wat Feast', 'Slow-simmered spicy chicken stew served with boiled egg, ayib cheese, and fresh injera.', 18.00, 1),
(3, 2, 'Jebena Buna Ceremony', 'Freshly roasted single-origin Yirgacheffe coffee served in traditional clay pot.', 5.50, 1),
(4, 2, 'Fresh Mango & Avocado Layered Juice', 'Chilled two-tone tropical smoothie with a squeeze of lime.', 4.75, 1),
(5, 3, 'Grilled Nile Perch Fillet', 'Herb-marinated tilapia/perch fillet served with roasted potatoes and lemon butter.', 21.00, 1),
(6, 3, 'Peppercorn Beef Tenderloin', '250g tenderloin grilled to order with sauteed greens and pepper sauce.', 24.50, 1),
(7, 4, 'Spiced Honey Cheesecake', 'Creamy baked cheesecake drizzled with wildflower highland honey.', 7.50, 1),
(8, 4, 'Seasonal Fruit Sorbet', 'Three scoops of mango, passionfruit, and strawberry sorbet.', 6.00, 0),
(9, 5, 'Margherita Wood-Fired Flatbread', 'San Marzano tomato, fresh mozzarella, and sweet basil leaves.', 13.00, 1),
(10, 5, 'Roasted Garlic & Rosemary Focaccia', 'Warm sea-salt focaccia with olive oil dip.', 8.50, 1),
(11, 6, 'Wild Mushroom Tagliatelle', 'Fresh ribbon pasta tossed in garlic herb cream with roasted mushrooms.', 16.50, 1),
(12, 6, 'Mediterranean Chickpea Bowl', 'Warm spiced chickpeas, cucumber, roasted peppers, and tahini dressing.', 13.75, 1);

INSERT IGNORE INTO reservations (id, user_id, restaurant_id, reservation_date, reservation_time, number_of_guests, status) VALUES
(1, 3, 1, '2027-01-10', '19:00:00', 4, 'CONFIRMED'),
(2, 4, 2, '2027-01-12', '20:00:00', 2, 'PENDING'),
(3, 3, 3, '2027-01-15', '13:00:00', 3, 'PENDING'),
(4, 4, 1, '2027-01-18', '18:30:00', 6, 'CANCELLED'),
(5, 3, 2, '2026-12-20', '19:30:00', 2, 'CONFIRMED');

INSERT IGNORE INTO reviews (id, user_id, restaurant_id, rating, comment) VALUES
(1, 3, 1, 5, 'Wonderful Doro Wat and authentic coffee ceremony. Warm service for our tour group!'),
(2, 4, 1, 4, 'Great flavors and cozy atmosphere, though evening seating fills up fast.'),
(3, 3, 2, 5, 'The grilled Nile perch and terrace view made for a memorable dinner.'),
(4, 4, 2, 4, 'Tender steak and attentive staff. Highly recommend reserving ahead.'),
(5, 3, 3, 5, 'Quiet garden courtyard and super fresh mushroom tagliatelle.');
