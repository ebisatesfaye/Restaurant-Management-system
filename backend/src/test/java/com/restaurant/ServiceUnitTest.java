package com.restaurant;

import com.restaurant.dao.MenuCategoryDao;
import com.restaurant.dao.MenuItemDao;
import com.restaurant.dao.ReservationDao;
import com.restaurant.dao.RestaurantDao;
import com.restaurant.dao.ReviewDao;
import com.restaurant.dao.UserDao;
import com.restaurant.model.MenuCategory;
import com.restaurant.model.MenuItem;
import com.restaurant.model.Reservation;
import com.restaurant.model.Restaurant;
import com.restaurant.model.Review;
import com.restaurant.model.User;
import com.restaurant.service.AuthService;
import com.restaurant.service.MenuService;
import com.restaurant.service.ReservationService;
import com.restaurant.service.ReviewService;
import com.restaurant.service.UserService;
import com.restaurant.util.ApiException;
import com.restaurant.util.AuthContext;
import com.restaurant.util.PasswordUtil;
import com.restaurant.util.TokenManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Service-layer unit tests using lightweight in-memory DAO fakes (no MySQL required).
 */
class ServiceUnitTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-29T12:00:00Z"), ZoneOffset.UTC);

    @AfterEach
    void cleanup() {
        TokenManager.clearAll();
    }

    @Test
    void authProfileUpdateEmailPasswordAndDeleteWork() throws Exception {
        FakeUserDao userDao = new FakeUserDao();
        AuthService authService = new AuthService(userDao);

        Map<String, Object> reg = authService.register("Hana Tadesse", "hana@example.com", "OldPass@123");
        String token1 = (String) reg.get("token");
        String token2 = (String) authService.login("hana@example.com", "OldPass@123").get("token");
        AuthContext ctx1 = TokenManager.validateToken(token1);

        User updated = authService.updateProfile(ctx1, "Hana T.", "+251-91-555-1234", "Bole, Addis Ababa", "Vegan");
        assertEquals("Hana T.", updated.getFullName());
        assertEquals("+251-91-555-1234", updated.getPhone());
        assertEquals("Bole, Addis Ababa", updated.getAddress());
        assertEquals("Vegan", updated.getBio());
        assertEquals("Hana T.", TokenManager.validateToken(token1).getFullName());

        // Email change validation
        userDao.seed("Other User", "taken@example.com", "Pass@123", "CUSTOMER");
        assertEquals(401, assertThrows(ApiException.class,
                () -> authService.changeEmail(ctx1, "new@example.com", "WrongPass")).getStatusCode());
        assertEquals(409, assertThrows(ApiException.class,
                () -> authService.changeEmail(ctx1, "taken@example.com", "OldPass@123")).getStatusCode());
        User emailUpdated = authService.changeEmail(ctx1, "hana.new@example.com", "OldPass@123");
        assertEquals("hana.new@example.com", emailUpdated.getEmail());
        assertEquals("hana.new@example.com", TokenManager.validateToken(token1).getEmail());

        // Password change validation + revokes other active sessions
        ApiException wrongPwd = assertThrows(ApiException.class,
                () -> authService.changePassword(ctx1, "WrongPass", "NewPass@456"));
        assertEquals(401, wrongPwd.getStatusCode());

        ApiException samePwd = assertThrows(ApiException.class,
                () -> authService.changePassword(ctx1, "OldPass@123", "OldPass@123"));
        assertEquals(400, samePwd.getStatusCode());

        authService.changePassword(ctx1, "OldPass@123", "NewPass@456");
        assertNotNull(authService.login("hana.new@example.com", "NewPass@456").get("token"));
        assertEquals(ctx1.getUserId(), TokenManager.validateToken(token1).getUserId());
        assertEquals(401, assertThrows(ApiException.class, () -> TokenManager.validateToken(token2)).getStatusCode());

        // Activity summary
        Map<String, Object> summary = authService.getProfileSummary(ctx1);
        assertEquals(ctx1.getUserId(), summary.get("userId"));
        assertEquals("CUSTOMER", summary.get("role"));

        // Self-delete account requires valid password and revokes sessions
        assertEquals(401, assertThrows(ApiException.class,
                () -> authService.deleteOwnAccount(ctx1, "OldPass@123")).getStatusCode());
        authService.deleteOwnAccount(ctx1, "NewPass@456");
        assertEquals(401, assertThrows(ApiException.class, () -> TokenManager.validateToken(token1)).getStatusCode());
    }

    @Test
    void lastAdminCannotSelfDelete() throws Exception {
        FakeUserDao userDao = new FakeUserDao();
        User admin = userDao.seed("Admin", "admin@example.com", "Admin@123", "ADMIN");
        AuthService authService = new AuthService(userDao);
        AuthContext adminCtx = new AuthContext("tok", admin.getId(), admin.getFullName(),
                admin.getEmail(), "ADMIN", Instant.now().plusSeconds(3600));

        ApiException ex = assertThrows(ApiException.class,
                () -> authService.deleteOwnAccount(adminCtx, "Admin@123"));
        assertEquals(400, ex.getStatusCode());
    }

    @Test
    void adminCannotDemoteOrDeleteLastAdmin() throws Exception {
        FakeUserDao userDao = new FakeUserDao();
        User admin = userDao.seed("Admin", "admin@example.com", "Admin@123", "ADMIN");
        AuthContext adminCtx = new AuthContext("tok", admin.getId(), admin.getFullName(),
                admin.getEmail(), "ADMIN", Instant.now().plusSeconds(3600));
        UserService userService = new UserService(userDao);

        ApiException demoteSelf = assertThrows(ApiException.class,
                () -> userService.updateUser(admin.getId(), "Admin", "MANAGER", adminCtx));
        assertEquals(400, demoteSelf.getStatusCode());

        ApiException deleteSelf = assertThrows(ApiException.class,
                () -> userService.deleteUser(admin.getId(), adminCtx));
        assertEquals(400, deleteSelf.getStatusCode());
    }

    @Test
    void reservationPreventsDuplicatesInvalidTransitionsAndPastCancel() throws Exception {
        FakeRestaurantDao restDao = new FakeRestaurantDao();
        Restaurant r = restDao.seed("Abyssinia", "08:00", "22:00");
        FakeReservationDao resDao = new FakeReservationDao();
        ReservationService service = new ReservationService(resDao, restDao, FIXED_CLOCK);

        AuthContext cust = new AuthContext("t1", 10, "Abebe", "a@b.com", "CUSTOMER", Instant.now().plusSeconds(3600));
        AuthContext other = new AuthContext("t2", 11, "Sara", "s@b.com", "CUSTOMER", Instant.now().plusSeconds(3600));
        AuthContext manager = new AuthContext("t3", 2, "Dawit", "m@b.com", "MANAGER", Instant.now().plusSeconds(3600));

        Reservation req = new Reservation();
        req.setRestaurantId(r.getId());
        req.setReservationDate("2026-12-30");
        req.setReservationTime("19:00");
        req.setNumberOfGuests(4);

        Reservation created = service.create(req, cust);
        assertEquals("PENDING", created.getStatus());

        // Duplicate booking by same user at same slot -> 409 Conflict
        ApiException dup = assertThrows(ApiException.class, () -> service.create(req, cust));
        assertEquals(409, dup.getStatusCode());

        // Customer cannot confirm or view another's booking
        ApiException otherView = assertThrows(ApiException.class, () -> service.getById(created.getId(), other));
        assertEquals(403, otherView.getStatusCode());
        ApiException custConfirm = assertThrows(ApiException.class,
                () -> service.updateStatus(created.getId(), "CONFIRMED", cust));
        assertEquals(403, custConfirm.getStatusCode());

        // Manager confirms -> cannot revert to PENDING
        Reservation confirmed = service.updateStatus(created.getId(), "CONFIRMED", manager);
        assertEquals("CONFIRMED", confirmed.getStatus());
        assertThrows(ApiException.class, () -> service.updateStatus(created.getId(), "PENDING", manager));

        // Cancel is terminal
        Reservation cancelled = service.updateStatus(created.getId(), "CANCELLED", cust);
        assertEquals("CANCELLED", cancelled.getStatus());
        assertThrows(ApiException.class, () -> service.updateStatus(created.getId(), "CONFIRMED", manager));

        // Customer cannot cancel a past reservation
        Reservation past = new Reservation();
        past.setUserId(cust.getUserId());
        past.setRestaurantId(r.getId());
        past.setReservationDate("2026-12-20");
        past.setReservationTime("18:00:00");
        past.setNumberOfGuests(2);
        past.setStatus("CONFIRMED");
        Reservation savedPast = resDao.create(past);

        ApiException cancelPast = assertThrows(ApiException.class,
                () -> service.updateStatus(savedPast.getId(), "CANCELLED", cust));
        assertEquals(400, cancelPast.getStatusCode());
    }

    @Test
    void reviewPreventsDuplicateAndEnforcesOwnership() throws Exception {
        FakeRestaurantDao restDao = new FakeRestaurantDao();
        Restaurant r = restDao.seed("Blue Nile", "09:00", "23:00");
        FakeReviewDao reviewDao = new FakeReviewDao();
        ReviewService service = new ReviewService(reviewDao, restDao);

        AuthContext author = new AuthContext("t1", 10, "Abebe", "a@b.com", "CUSTOMER", Instant.now().plusSeconds(3600));
        AuthContext other = new AuthContext("t2", 11, "Sara", "s@b.com", "CUSTOMER", Instant.now().plusSeconds(3600));
        AuthContext admin = new AuthContext("t3", 1, "Admin", "adm@b.com", "ADMIN", Instant.now().plusSeconds(3600));

        Review input = new Review();
        input.setRestaurantId(r.getId());
        input.setRating(5);
        input.setComment("Great food!");

        Review created = service.create(input, author);
        ApiException dup = assertThrows(ApiException.class, () -> service.create(input, author));
        assertEquals(409, dup.getStatusCode());

        // Non-author cannot edit or delete
        ApiException otherEdit = assertThrows(ApiException.class, () -> service.update(created.getId(), input, other));
        assertEquals(403, otherEdit.getStatusCode());
        ApiException otherDelete = assertThrows(ApiException.class, () -> service.delete(created.getId(), other));
        assertEquals(403, otherDelete.getStatusCode());

        // Author can edit
        Review editReq = new Review();
        editReq.setRating(4);
        editReq.setComment("Very good overall.");
        Review updated = service.update(created.getId(), editReq, author);
        assertEquals(4, updated.getRating());
        assertEquals("Very good overall.", updated.getComment());

        // Admin can delete (moderation)
        service.delete(created.getId(), admin);
        assertEquals(0, reviewDao.findByRestaurantId(r.getId()).size());
    }

    @Test
    void menuServiceGroupsFullMenuWithoutNPlusOne() throws Exception {
        FakeRestaurantDao restDao = new FakeRestaurantDao();
        Restaurant r = restDao.seed("Lalibela", "09:00", "21:30");
        FakeMenuCategoryDao catDao = new FakeMenuCategoryDao();
        FakeMenuItemDao itemDao = new FakeMenuItemDao();
        MenuService service = new MenuService(catDao, itemDao, restDao);

        MenuCategory catInput = new MenuCategory();
        catInput.setRestaurantId(r.getId());
        catInput.setName("Mains");
        catInput.setDescription("Main dishes");
        MenuCategory cat = service.createCategory(catInput);

        MenuItem itemInput = new MenuItem();
        itemInput.setCategoryId(cat.getId());
        itemInput.setName("Doro Wat");
        itemInput.setPrice(new BigDecimal("18.50"));
        service.createItem(itemInput);

        Map<String, Object> fullMenu = service.getFullMenu(r.getId());
        assertEquals(r.getId(), fullMenu.get("restaurantId"));
        assertEquals(1, ((List<?>) fullMenu.get("categories")).size());
        assertEquals(1, ((List<?>) fullMenu.get("items")).size());
        assertEquals(1, itemDao.findByRestaurantCalls);
        assertEquals(0, itemDao.findByCategoryCalls);
    }

    /* ---------------- Lightweight In-Memory Fake DAOs ---------------- */

    private static class FakeUserDao extends UserDao {
        private final Map<Integer, User> store = new LinkedHashMap<>();
        private final AtomicInteger seq = new AtomicInteger(1);

        User seed(String name, String email, String rawPwd, String role) {
            User u = new User(seq.getAndIncrement(), name, email, PasswordUtil.hashPassword(rawPwd), role, "2026-12-29T00:00:00Z");
            store.put(u.getId(), u);
            return u;
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return store.values().stream().filter(u -> u.getEmail().equalsIgnoreCase(email)).findFirst();
        }

        @Override
        public Optional<User> findById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public User create(User user) {
            int id = seq.getAndIncrement();
            User saved = new User(id, user.getFullName(), user.getEmail(), user.getPassword(), user.getRole(), "2026-12-29T00:00:00Z");
            store.put(id, saved);
            return saved;
        }

        @Override
        public boolean updateProfile(int id, String fullName) {
            User u = store.get(id);
            if (u == null) return false;
            u.setFullName(fullName);
            return true;
        }

        @Override
        public boolean updateProfile(int id, String fullName, String phone, String address, String bio) {
            User u = store.get(id);
            if (u == null) return false;
            u.setFullName(fullName);
            u.setPhone(phone);
            u.setAddress(address);
            u.setBio(bio);
            return true;
        }

        @Override
        public boolean updateEmail(int id, String email) {
            User u = store.get(id);
            if (u == null) return false;
            u.setEmail(email);
            return true;
        }

        @Override
        public Map<String, Object> getActivitySummary(int userId) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("totalReservations", 0);
            m.put("pendingReservations", 0);
            m.put("confirmedReservations", 0);
            m.put("cancelledReservations", 0);
            m.put("totalReviews", 0);
            return m;
        }

        @Override
        public boolean updatePassword(int id, String hashedPassword) {
            User u = store.get(id);
            if (u == null) return false;
            u.setPassword(hashedPassword);
            return true;
        }

        @Override
        public boolean update(int id, String fullName, String role) {
            User u = store.get(id);
            if (u == null) return false;
            u.setFullName(fullName);
            u.setRole(role);
            return true;
        }

        @Override
        public boolean deleteById(int id) {
            return store.remove(id) != null;
        }

        @Override
        public int countByRole(String role) {
            return (int) store.values().stream().filter(u -> role.equals(u.getRole())).count();
        }
    }

    private static class FakeRestaurantDao extends RestaurantDao {
        private final Map<Integer, Restaurant> store = new LinkedHashMap<>();
        private final AtomicInteger seq = new AtomicInteger(1);

        Restaurant seed(String name, String open, String close) {
            Restaurant r = new Restaurant();
            r.setId(seq.getAndIncrement());
            r.setName(name);
            r.setOpeningTime(open);
            r.setClosingTime(close);
            store.put(r.getId(), r);
            return r;
        }

        @Override
        public Optional<Restaurant> findById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public boolean existsById(int id) {
            return store.containsKey(id);
        }
    }

    private static class FakeReservationDao extends ReservationDao {
        private final Map<Integer, Reservation> store = new LinkedHashMap<>();
        private final AtomicInteger seq = new AtomicInteger(1);

        @Override
        public Reservation create(Reservation r) {
            r.setId(seq.getAndIncrement());
            store.put(r.getId(), r);
            return r;
        }

        @Override
        public Optional<Reservation> findById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public boolean existsActiveDuplicate(int userId, int restaurantId, String date, String time) {
            return store.values().stream().anyMatch(r ->
                    r.getUserId() == userId
                            && r.getRestaurantId().equals(restaurantId)
                            && r.getReservationDate().equals(date)
                            && r.getReservationTime().equals(time)
                            && !"CANCELLED".equals(r.getStatus()));
        }

        @Override
        public boolean updateStatus(int id, String status) {
            Reservation r = store.get(id);
            if (r == null) return false;
            r.setStatus(status);
            return true;
        }
    }

    private static class FakeReviewDao extends ReviewDao {
        private final Map<Integer, Review> store = new LinkedHashMap<>();
        private final AtomicInteger seq = new AtomicInteger(1);

        @Override
        public Review create(Review rv) {
            rv.setId(seq.getAndIncrement());
            store.put(rv.getId(), rv);
            return rv;
        }

        @Override
        public Optional<Review> findById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public boolean existsByUserAndRestaurant(int userId, int restaurantId) {
            return store.values().stream()
                    .anyMatch(rv -> rv.getUserId() == userId && rv.getRestaurantId().equals(restaurantId));
        }

        @Override
        public boolean update(int id, int rating, String comment) {
            Review rv = store.get(id);
            if (rv == null) return false;
            rv.setRating(rating);
            rv.setComment(comment);
            return true;
        }

        @Override
        public boolean deleteById(int id) {
            return store.remove(id) != null;
        }

        @Override
        public List<Review> findByRestaurantId(int restaurantId) {
            List<Review> list = new ArrayList<>();
            for (Review rv : store.values()) {
                if (rv.getRestaurantId().equals(restaurantId)) list.add(rv);
            }
            return list;
        }
    }

    private static class FakeMenuCategoryDao extends MenuCategoryDao {
        private final Map<Integer, MenuCategory> store = new LinkedHashMap<>();
        private final AtomicInteger seq = new AtomicInteger(1);

        @Override
        public MenuCategory create(MenuCategory c) {
            c.setId(seq.getAndIncrement());
            store.put(c.getId(), c);
            return c;
        }

        @Override
        public Optional<MenuCategory> findById(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public List<MenuCategory> findByRestaurantId(int restaurantId) {
            List<MenuCategory> list = new ArrayList<>();
            for (MenuCategory c : store.values()) {
                if (c.getRestaurantId().equals(restaurantId)) list.add(c);
            }
            return list;
        }

        @Override
        public boolean existsByRestaurantAndName(int restaurantId, String name, Integer excludeId) {
            return store.values().stream().anyMatch(c ->
                    c.getRestaurantId().equals(restaurantId)
                            && c.getName().equalsIgnoreCase(name)
                            && (excludeId == null || c.getId() != excludeId));
        }
    }

    private static class FakeMenuItemDao extends MenuItemDao {
        private final Map<Integer, MenuItem> store = new LinkedHashMap<>();
        private final AtomicInteger seq = new AtomicInteger(1);
        int findByRestaurantCalls = 0;
        int findByCategoryCalls = 0;

        @Override
        public MenuItem create(MenuItem item) {
            item.setId(seq.getAndIncrement());
            store.put(item.getId(), item);
            return item;
        }

        @Override
        public List<MenuItem> findByRestaurantId(int restaurantId) {
            findByRestaurantCalls++;
            return new ArrayList<>(store.values());
        }

        @Override
        public List<MenuItem> findByCategoryId(int categoryId) {
            findByCategoryCalls++;
            return new ArrayList<>(store.values());
        }
    }
}
