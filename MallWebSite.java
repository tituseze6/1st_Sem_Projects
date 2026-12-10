import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

// --- 1. DATA MODELS ---

class UserAccount {
    String username;
    String password;
    double totalSpent;
    int itemsBought;
    boolean isAdmin;

    public UserAccount(String username, String password, boolean isAdmin) {
        this.username = username;
        this.password = password;
        this.totalSpent = 0.0;
        this.itemsBought = 0;
        this.isAdmin = isAdmin;
    }
}

class Product {
    String name;
    String shopName;
    int stockQuantity;
    String nextRestockDate;
    double price;
    int soldQuantity;

    public Product(String name, String shopName, int stockQuantity, String nextRestockDate, double price, int soldQuantity) {
        this.name = name;
        this.shopName = shopName;
        this.stockQuantity = stockQuantity;
        this.nextRestockDate = nextRestockDate;
        this.price = price;
        this.soldQuantity = soldQuantity;
    }

    public double getTotalSales() {
        return price * soldQuantity;
    }
}

class ProductNode {
    Product product;
    ProductNode left, right;

    public ProductNode(Product product) {
        this.product = product;
        this.left = null;
        this.right = null;
    }
}

class ProductBST {
    ProductNode root;

    public void insert(Product product) {
        root = insertRec(root, product);
    }

    private ProductNode insertRec(ProductNode root, Product product) {
        if (root == null) {
            return new ProductNode(product);
        }
        if (product.name.compareToIgnoreCase(root.product.name) < 0) {
            root.left = insertRec(root.left, product);
        } else if (product.name.compareToIgnoreCase(root.product.name) > 0) {
            root.right = insertRec(root.right, product);
        }
        return root;
    }

    public Product searchExact(String name) {
        ProductNode res = searchExactRec(root, name);
        return res != null ? res.product : null;
    }

    private ProductNode searchExactRec(ProductNode node, String name) {
        if (node == null || node.product.name.equalsIgnoreCase(name)) {
            return node;
        }
        if (name.compareToIgnoreCase(node.product.name) < 0) {
            return searchExactRec(node.left, name);
        }
        return searchExactRec(node.right, name);
    }

    public void searchPartial(ProductNode node, String keyword, List<Product> results) {
        if (node != null) {
            searchPartial(node.left, keyword, results);
            if (node.product.name.toLowerCase().contains(keyword.toLowerCase())) {
                results.add(node.product);
            }
            searchPartial(node.right, keyword, results);
        }
    }

    public void collectAllProducts(ProductNode node, List<Product> list) {
        if (node != null) {
            collectAllProducts(node.left, list);
            list.add(node.product);
            collectAllProducts(node.right, list);
        }
    }

    public List<Product> getAllProducts() {
        List<Product> list = new ArrayList<>();
        collectAllProducts(root, list);
        return list;
    }
}

class Shop {
    String name;
    ProductBST inventory;
    double previousYearRevenue;

    public Shop(String name, double previousYearRevenue) {
        this.name = name;
        this.previousYearRevenue = previousYearRevenue;
        this.inventory = new ProductBST();
    }

    public void addProduct(String name, int stockQuantity, String nextRestockDate, double price, int soldQuantity) {
        inventory.insert(new Product(name, this.name, stockQuantity, nextRestockDate, price, soldQuantity));
    }

    public double getCurrentRevenue() {
        return inventory.getAllProducts().stream().mapToDouble(Product::getTotalSales).sum();
    }
}

class MallGraph {
    Map<String, Shop> shopMap = new LinkedHashMap<>();
    Map<Shop, List<Shop>> adjacencyList = new HashMap<>();

    public void addShop(Shop shop) {
        shopMap.put(shop.name, shop);
        adjacencyList.putIfAbsent(shop, new ArrayList<>());
    }

    public void addWalkway(String shopName1, String shopName2) {
        Shop s1 = shopMap.get(shopName1);
        Shop s2 = shopMap.get(shopName2);
        if (s1 != null && s2 != null) {
            adjacencyList.get(s1).add(s2);
            adjacencyList.get(s2).add(s1);
        }
    }

    public Shop getShop(String name) {
        return shopMap.get(name);
    }

    public List<Shop> getAllShops() {
        return new ArrayList<>(shopMap.values());
    }

    public List<Product> getAllAvailableMallProducts() {
        Map<String, Product> uniqueInStock = new LinkedHashMap<>();
        for (Shop shop : shopMap.values()) {
            for (Product p : shop.inventory.getAllProducts()) {
                if (p.stockQuantity > 0 && !uniqueInStock.containsKey(p.name.toLowerCase())) {
                    uniqueInStock.put(p.name.toLowerCase(), p);
                }
            }
        }
        return new ArrayList<>(uniqueInStock.values());
    }

    public List<String> findAlternativesBFS(Shop startShop, String keyword, String[] matchedItemName) {
        List<String> altShops = new ArrayList<>();
        Queue<Shop> queue = new LinkedList<>();
        Set<Shop> visited = new HashSet<>();

        queue.add(startShop);
        visited.add(startShop);

        while (!queue.isEmpty()) {
            Shop currentShop = queue.poll();

            if (currentShop != startShop) {
                List<Product> partialMatches = new ArrayList<>();
                currentShop.inventory.searchPartial(currentShop.inventory.root, keyword, partialMatches);

                for (Product p : partialMatches) {
                    if (p.stockQuantity > 0) {
                        altShops.add("\"" + currentShop.name + "\"");
                        if (matchedItemName[0].isEmpty()) {
                            matchedItemName[0] = p.name;
                        }
                        break;
                    }
                }
            }
            for (Shop neighbor : adjacencyList.getOrDefault(currentShop, new ArrayList<>())) {
                if (!visited.contains(neighbor)) {
                    visited.add(neighbor);
                    queue.add(neighbor);
                }
            }
        }
        return altShops;
    }
}

// --- 2. BASIC ALGORITHMIC PROBLEM SOLVING ENGINE ---

class AlgorithmEngine {

    public static List<Product> mergeSortByPrice(List<Product> products) {
        if (products.size() <= 1) return products;

        int mid = products.size() / 2;
        List<Product> left = mergeSortByPrice(new ArrayList<>(products.subList(0, mid)));
        List<Product> right = mergeSortByPrice(new ArrayList<>(products.subList(mid, products.size())));

        return merge(left, right);
    }

    private static List<Product> merge(List<Product> left, List<Product> right) {
        List<Product> merged = new ArrayList<>();
        int i = 0, j = 0;
        while (i < left.size() && j < right.size()) {
            if (left.get(i).price <= right.get(j).price) {
                merged.add(left.get(i++));
            } else {
                merged.add(right.get(j++));
            }
        }
        while (i < left.size()) merged.add(left.get(i++));
        while (j < right.size()) merged.add(right.get(j++));
        return merged;
    }

    public static Product binarySearchByPrice(List<Product> sortedProducts, double targetPrice) {
        int low = 0, high = sortedProducts.size() - 1;
        while (low <= high) {
            int mid = low + (high - low) / 2;
            double midPrice = sortedProducts.get(mid).price;
            if (Math.abs(midPrice - targetPrice) < 0.01) {
                return sortedProducts.get(mid);
            } else if (midPrice < targetPrice) {
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return null;
    }

    public static List<Product> solveGreedyMaxItems(List<Product> availableProducts, int budget) {
        List<Product> sorted = mergeSortByPrice(availableProducts);
        List<Product> selected = new ArrayList<>();
        int remainingBudget = budget;

        for (Product p : sorted) {
            int price = (int) Math.round(p.price);
            if (price <= remainingBudget) {
                selected.add(p);
                remainingBudget -= price;
            }
        }
        return selected;
    }

    public static List<Product> solveDPKnapsack(List<Product> availableProducts, int budget) {
        if (budget < 0) budget = 0;
        int n = availableProducts.size();
        int[][] dp = new int[n + 1][budget + 1];

        for (int i = 1; i <= n; i++) {
            Product current = availableProducts.get(i - 1);
            int cost = (int) Math.round(current.price);
            int value = current.soldQuantity;

            for (int w = 0; w <= budget; w++) {
                if (cost <= w) {
                    dp[i][w] = Math.max(dp[i - 1][w], dp[i - 1][w - cost] + value);
                } else {
                    dp[i][w] = dp[i - 1][w];
                }
            }
        }

        List<Product> optimalSet = new ArrayList<>();
        int w = budget;
        for (int i = n; i > 0 && w > 0; i--) {
            if (dp[i][w] != dp[i - 1][w]) {
                Product chosen = availableProducts.get(i - 1);
                optimalSet.add(chosen);
                w -= (int) Math.round(chosen.price);
            }
        }
        return optimalSet;
    }

    public static List<List<Product>> solveBacktrackingGiftCard(List<Product> availableProducts, int targetGiftCard) {
        List<List<Product>> validCombinations = new ArrayList<>();
        backtrackHelper(availableProducts, targetGiftCard, 0, new ArrayList<>(), validCombinations);
        return validCombinations;
    }

    private static void backtrackHelper(List<Product> products, int remaining, int startIdx,
                                        List<Product> currentCombo, List<List<Product>> results) {
        if (remaining == 0) {
            results.add(new ArrayList<>(currentCombo));
            return;
        }
        if (remaining < 0 || startIdx >= products.size()) {
            return;
        }

        for (int i = startIdx; i < products.size(); i++) {
            Product p = products.get(i);
            int price = (int) Math.round(p.price);

            currentCombo.add(p);
            backtrackHelper(products, remaining - price, i + 1, currentCombo, results);
            currentCombo.remove(currentCombo.size() - 1);
        }
    }
}

// --- 3. MAIN APPLICATION & REAL-TIME SYNC SERVER ---

public class MallWebSite {
    static final MallGraph mall = new MallGraph();
    static final Map<String, UserAccount> users = new LinkedHashMap<>();
    static final List<String> recentOrders = new ArrayList<>();

    // Real-time synchronization state across all connected browser tabs/users
    static final AtomicLong stateVersion = new AtomicLong(1);
    static volatile String latestActivityMessage = "Welcome! Live multi-user inventory sync is active.";
    static volatile String latestBuyer = "";

    public static void main(String[] args) throws Exception {
        setupUsers();
        setupMallData();

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        // Pages
        server.createContext("/login", new LoginFrontendHandler());
        server.createContext("/admin-login", new AdminLoginFrontendHandler());
        server.createContext("/", new FrontendHandler());
        server.createContext("/admin", new AdminFrontendHandler());

        // APIs
        server.createContext("/api/login", new LoginApiHandler());
        server.createContext("/api/sync", new SyncApiHandler());
        server.createContext("/api/search", new SearchApiHandler());
        server.createContext("/api/buy", new BuyApiHandler());
        server.createContext("/api/algorithms", new AlgorithmApiHandler());
        server.createContext("/api/admin", new AdminApiHandler());

        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("\nMall Server Running with Real-Time Multi-User Sync!");
        System.out.println("User Login:       http://localhost:8080/login");
        System.out.println("Admin Login:      http://localhost:8080/admin-login");
        System.out.println("Storefront UI:    http://localhost:8080");
        System.out.println("Admin Console:    http://localhost:8080/admin");
    }

    private static void setupUsers() {
        // Shoppers (isAdmin = false)
        users.put("alice", new UserAccount("Alice", "pass123", false));
        users.put("bob", new UserAccount("Bob", "pass123", false));
        users.put("charlie", new UserAccount("Charlie", "pass123", false));
        // Administrator (isAdmin = true)
        users.put("admin", new UserAccount("Admin", "admin123", true));
    }

    private static void setupMallData() {
        Shop shop1 = new Shop("Fashion Hub", 15000.00);
        shop1.addProduct("Denim Jeans", 0, "Friday, Oct 23rd", 45.00, 120);
        shop1.addProduct("White T-Shirt", 15, "In Stock", 20.00, 350);
        shop1.addProduct("Running Sneakers", 5, "In Stock", 85.00, 95);
        shop1.addProduct("Cotton Cap", 20, "In Stock", 15.00, 210);

        Shop shop2 = new Shop("Style Icon", 18500.00);
        shop2.addProduct("Leather Jacket", 2, "In Stock", 250.00, 30);
        shop2.addProduct("Designer Perfume", 10, "In Stock", 120.00, 60);
        shop2.addProduct("Denim Jeans", 8, "In Stock", 60.00, 150);

        Shop shop3 = new Shop("Tech World", 32000.00);
        shop3.addProduct("Wireless Mouse", 0, "Monday, Oct 26th", 35.00, 200);
        shop3.addProduct("Mechanical Keyboard", 3, "In Stock", 110.00, 150);
        shop3.addProduct("USB-C Hub", 14, "In Stock", 40.00, 190);

        Shop shop4 = new Shop("Gadget Guru", 28000.00);
        shop4.addProduct("Wireless Mouse", 12, "In Stock", 40.00, 180);
        shop4.addProduct("Fast Phone Charger", 25, "In Stock", 25.00, 500);

        mall.addShop(shop1);
        mall.addShop(shop2);
        mall.addShop(shop3);
        mall.addShop(shop4);

        mall.addWalkway("Fashion Hub", "Style Icon");
        mall.addWalkway("Style Icon", "Tech World");
        mall.addWalkway("Tech World", "Gadget Guru");
    }

    private static Map<String, String> parseQueryParams(String query) {
        Map<String, String> params = new HashMap<>();
        if (query != null) {
            for (String param : query.split("&")) {
                String[] pair = param.split("=");
                if (pair.length > 1) {
                    params.put(pair[0], URLDecoder.decode(pair[1], StandardCharsets.UTF_8));
                }
            }
        }
        return params;
    }

    private static void sendJsonResponse(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    // --- 4. BACKEND API HANDLERS ---

    // Handles User & Admin Registration/Login
    static class LoginApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            String rawUser = params.getOrDefault("user", "").trim();
            String pass = params.getOrDefault("pass", "").trim();
            String action = params.getOrDefault("action", "login").trim();
            String role = params.getOrDefault("role", "user").trim();
            boolean isRequestingAdmin = "admin".equals(role);

            if (rawUser.isEmpty() || pass.isEmpty()) {
                sendJsonResponse(exchange, "{\"status\": \"error\", \"message\": \"Please enter both username and password.\"}");
                return;
            }

            synchronized (mall) {
                String key = rawUser.toLowerCase();
                UserAccount acc = users.get(key);

                if ("register".equals(action)) {
                    if (acc != null) {
                        sendJsonResponse(exchange, "{\"status\": \"error\", \"message\": \"Username already exists. Please sign in or choose another name.\"}");
                        return;
                    }
                    String display = rawUser.substring(0, 1).toUpperCase() + rawUser.substring(1);
                    acc = new UserAccount(display, pass, isRequestingAdmin);
                    users.put(key, acc);
                } else {
                    // Login Process
                    if (acc == null) {
                        sendJsonResponse(exchange, "{\"status\": \"error\", \"message\": \"Account not found. Please register first.\"}");
                        return;
                    } else if (!acc.password.equals(pass)) {
                        sendJsonResponse(exchange, "{\"status\": \"error\", \"message\": \"Incorrect password.\"}");
                        return;
                    } else if (isRequestingAdmin && !acc.isAdmin) {
                        sendJsonResponse(exchange, "{\"status\": \"error\", \"message\": \"Access Denied. You do not have administrator privileges.\"}");
                        return;
                    }
                }

                String json = String.format(Locale.US,
                    "{\"status\": \"success\", \"username\": \"%s\", \"totalSpent\": %.2f, \"itemsBought\": %d, \"isAdmin\": %b}",
                    acc.username, acc.totalSpent, acc.itemsBought, acc.isAdmin
                );
                sendJsonResponse(exchange, json);
            }
        }
    }

    static class SyncApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            String userKey = params.getOrDefault("user", "").trim().toLowerCase();

            synchronized (mall) {
                UserAccount acc = users.get(userKey);
                double spent = acc != null ? acc.totalSpent : 0.0;
                int bought = acc != null ? acc.itemsBought : 0;

                String json = String.format(Locale.US,
                    "{\"version\": %d, \"lastEvent\": \"%s\", \"lastBuyer\": \"%s\", \"userSpent\": %.2f, \"userBought\": %d}",
                    stateVersion.get(), latestActivityMessage, latestBuyer, spent, bought
                );
                sendJsonResponse(exchange, json);
            }
        }
    }

    static class BuyApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            String shopName = params.getOrDefault("shop", "").trim();
            String itemName = params.getOrDefault("item", "").trim();
            String buyerName = params.getOrDefault("user", "Guest").trim();

            synchronized (mall) {
                Shop shop = mall.getShop(shopName);
                if (shop == null) {
                    sendJsonResponse(exchange, "{\"status\": \"error\", \"message\": \"Shop not found.\"}");
                    return;
                }

                Product product = shop.inventory.searchExact(itemName);
                if (product == null) {
                    List<Product> matches = new ArrayList<>();
                    shop.inventory.searchPartial(shop.inventory.root, itemName.toLowerCase(), matches);
                    if (!matches.isEmpty()) product = matches.get(0);
                }

                if (product == null || product.stockQuantity <= 0) {
                    sendJsonResponse(exchange, "{\"status\": \"error\", \"message\": \"Sorry, another user just bought the last unit!\"}");
                    return;
                }

                product.stockQuantity -= 1;
                product.soldQuantity += 1;
                if (product.stockQuantity == 0) {
                    product.nextRestockDate = "Next Wednesday (Auto-Scheduled)";
                }

                UserAccount buyerAcc = users.get(buyerName.toLowerCase());
                if (buyerAcc == null) {
                    buyerAcc = new UserAccount(buyerName, "pass123", false);
                    users.put(buyerName.toLowerCase(), buyerAcc);
                }
                buyerAcc.totalSpent += product.price;
                buyerAcc.itemsBought += 1;

                latestBuyer = buyerAcc.username;
                latestActivityMessage = buyerAcc.username + " bought 1x " + product.name + " from " + shop.name + " (USD " + String.format(Locale.US, "%.2f", product.price) + ") — " + product.stockQuantity + " left in stock.";
                recentOrders.add(0, latestActivityMessage);
                if (recentOrders.size() > 8) {
                    recentOrders.remove(recentOrders.size() - 1);
                }
                long newVer = stateVersion.incrementAndGet();

                String json = String.format(Locale.US,
                    "{\"status\": \"success\", \"version\": %d, \"item\": \"%s\", \"shop\": \"%s\", \"price\": %.2f, \"remainingStock\": %d, \"userSpent\": %.2f, \"userBought\": %d}",
                    newVer, product.name, shop.name, product.price, product.stockQuantity, buyerAcc.totalSpent, buyerAcc.itemsBought
                );
                sendJsonResponse(exchange, json);
            }
        }
    }

    static class AlgorithmApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            int budget = 100;
            if (params.containsKey("budget")) {
                try {
                    budget = Integer.parseInt(params.get("budget").trim());
                } catch (NumberFormatException ignored) {}
            }
            if (budget < 1) budget = 100;
            if (budget > 2000) budget = 2000;

            synchronized (mall) {
                List<Product> available = mall.getAllAvailableMallProducts();

                List<Product> sorted = AlgorithmEngine.mergeSortByPrice(available);
                Product exactMatch = AlgorithmEngine.binarySearchByPrice(sorted, budget);
                String binarySearchMsg = (exactMatch != null)
                        ? exactMatch.name + " at " + exactMatch.shopName + " (USD " + budget + ")"
                        : "No single item is priced at exactly USD " + budget;

                List<Product> greedyList = AlgorithmEngine.solveGreedyMaxItems(available, budget);
                StringBuilder greedyJson = new StringBuilder("[");
                for (int i = 0; i < greedyList.size(); i++) {
                    Product p = greedyList.get(i);
                    greedyJson.append(String.format(Locale.US, "\"%s (USD %.0f at %s)\"", p.name, p.price, p.shopName));
                    if (i < greedyList.size() - 1) greedyJson.append(",");
                }
                greedyJson.append("]");

                List<Product> dpList = AlgorithmEngine.solveDPKnapsack(available, budget);
                int totalScore = 0;
                StringBuilder dpJson = new StringBuilder("[");
                for (int i = 0; i < dpList.size(); i++) {
                    Product p = dpList.get(i);
                    totalScore += p.soldQuantity;
                    dpJson.append(String.format(Locale.US, "\"%s (USD %.0f at %s)\"", p.name, p.price, p.shopName));
                    if (i < dpList.size() - 1) dpJson.append(",");
                }
                dpJson.append("]");

                List<List<Product>> btCombos = AlgorithmEngine.solveBacktrackingGiftCard(available, budget);
                StringBuilder btJson = new StringBuilder("[");
                for (int i = 0; i < btCombos.size(); i++) {
                    List<Product> bundle = btCombos.get(i);
                    List<String> items = new ArrayList<>();
                    for (Product p : bundle) items.add(p.name + " (USD " + (int) p.price + ")");
                    btJson.append("\"").append(String.join(" + ", items)).append("\"");
                    if (i < btCombos.size() - 1) btJson.append(",");
                }
                btJson.append("]");

                String json = String.format(Locale.US,
                    "{\"budget\": %d, \"binarySearch\": \"%s\", \"greedy\": %s, \"dpItems\": %s, \"dpScore\": %d, \"backtracking\": %s}",
                    budget, binarySearchMsg, greedyJson, dpJson, totalScore, btJson
                );
                sendJsonResponse(exchange, json);
            }
        }
    }

    static class AdminApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            synchronized (mall) {
                List<Shop> allShops = mall.getAllShops();
                allShops.sort((s1, s2) -> Double.compare(s2.getCurrentRevenue(), s1.getCurrentRevenue()));

                double mallTotalRevenue = 0;
                int mallTotalSold = 0;

                StringBuilder json = new StringBuilder("{\"shops\": [");
                for (int i = 0; i < allShops.size(); i++) {
                    Shop shop = allShops.get(i);
                    List<Product> products = shop.inventory.getAllProducts();

                    double currentRevenue = shop.getCurrentRevenue();
                    mallTotalRevenue += currentRevenue;
                    double prevRevenue = shop.previousYearRevenue;
                    double growth = ((currentRevenue - prevRevenue) / prevRevenue) * 100;
                    int rank = i + 1;

                    Product maxSold = null;
                    Product minSold = null;

                    StringBuilder invJson = new StringBuilder("[");
                    for (int j = 0; j < products.size(); j++) {
                        Product p = products.get(j);
                        mallTotalSold += p.soldQuantity;
                        if (maxSold == null || p.soldQuantity > maxSold.soldQuantity) maxSold = p;
                        if (minSold == null || p.soldQuantity < minSold.soldQuantity) minSold = p;

                        invJson.append(String.format(Locale.US,
                            "{\"name\": \"%s\", \"stock\": %d, \"sold\": %d, \"price\": %.2f, \"revenue\": %.2f}",
                            p.name, p.stockQuantity, p.soldQuantity, p.price, p.getTotalSales()
                        ));
                        if (j < products.size() - 1) invJson.append(",");
                    }
                    invJson.append("]");

                    String highestSoldName = maxSold != null ? maxSold.name + " (" + maxSold.soldQuantity + " sold)" : "N/A";
                    String lowestSoldName = minSold != null ? minSold.name + " (" + minSold.soldQuantity + " sold)" : "N/A";

                    json.append(String.format(Locale.US,
                        "{\"name\": \"%s\", \"currentRevenue\": %.2f, \"prevYearRevenue\": %.2f, \"growth\": %.2f, \"rank\": %d, \"highestSold\": \"%s\", \"lowestSold\": \"%s\", \"inventory\": %s}",
                        shop.name, currentRevenue, prevRevenue, growth, rank, highestSoldName, lowestSoldName, invJson
                    ));
                    if (i < allShops.size() - 1) json.append(",");
                }

                StringBuilder ordersJson = new StringBuilder("[");
                for (int i = 0; i < recentOrders.size(); i++) {
                    ordersJson.append("\"").append(recentOrders.get(i)).append("\"");
                    if (i < recentOrders.size() - 1) ordersJson.append(",");
                }
                ordersJson.append("]");

                json.append(String.format(Locale.US,
                    "], \"totalShops\": %d, \"mallTotalRevenue\": %.2f, \"mallTotalSold\": %d, \"version\": %d, \"recentOrders\": %s}",
                    allShops.size(), mallTotalRevenue, mallTotalSold, stateVersion.get(), ordersJson
                ));

                sendJsonResponse(exchange, json.toString());
            }
        }
    }

    static class SearchApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getQuery());
            String shopName = params.getOrDefault("shop", "").trim();
            String searchTerm = params.getOrDefault("item", "").trim().toLowerCase();

            synchronized (mall) {
                Shop targetShop = mall.getShop(shopName);
                if (targetShop == null) {
                    sendJsonResponse(exchange, "{\"status\": \"error\", \"message\": \"Shop not found.\"}");
                    return;
                }

                List<Product> localMatches = new ArrayList<>();
                targetShop.inventory.searchPartial(targetShop.inventory.root, searchTerm, localMatches);
                Product targetProduct = localMatches.isEmpty() ? null : localMatches.get(0);

                if (targetProduct != null && targetProduct.stockQuantity > 0) {
                    sendJsonResponse(exchange, String.format(Locale.US,
                            "{\"status\": \"success\", \"matchedItem\": \"%s\", \"quantity\": %d, \"price\": %.2f}",
                            targetProduct.name, targetProduct.stockQuantity, targetProduct.price));
                    return;
                }

                String[] matchedItemNameHolder = { (targetProduct != null) ? targetProduct.name : "" };
                String restock = (targetProduct != null) ? targetProduct.nextRestockDate : "Not carried by this shop";
                List<String> altShops = mall.findAlternativesBFS(targetShop, searchTerm, matchedItemNameHolder);
                String finalMatchedName = matchedItemNameHolder[0];

                if (finalMatchedName.isEmpty()) {
                    sendJsonResponse(exchange, "{\"status\": \"error\", \"message\": \"No matching items found anywhere in the mall.\"}");
                    return;
                }

                sendJsonResponse(exchange, String.format(Locale.US,
                        "{\"status\": \"out_of_stock\", \"matchedItem\": \"%s\", \"restock\": \"%s\", \"alternatives\": [%s]}",
                        finalMatchedName, restock, String.join(",", altShops)));
            }
        }
    }

    // --- 5. FRONTEND UIs ---

    // Dedicated Shopper Login Page UI
    static class LoginFrontendHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String html = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <title>Shopper Portal | Grand Mall</title>
                    <style>
                        * { box-sizing: border-box; }
                        body { font-family: 'Segoe UI', sans-serif; background: #f1f5f9; color: #1e293b; margin: 0; display: flex; justify-content: center; align-items: center; min-height: 100vh; }
                        .login-card { background: #ffffff; width: 100%; max-width: 420px; padding: 32px; border-radius: 14px; border: 1px solid #e2e8f0; box-shadow: 0 10px 25px rgba(0,0,0,0.06); }
                        .title { font-size: 22px; font-weight: 700; color: #0f172a; margin-bottom: 6px; text-align: center; }
                        .subtitle { font-size: 13px; color: #64748b; text-align: center; margin-bottom: 24px; }
                        .admin-link { display: block; text-align: center; margin-bottom: 20px; font-size: 12px; color: #2563eb; text-decoration: none; font-weight: 600; }
                        
                        .tab-container { display: flex; margin-bottom: 24px; border-bottom: 2px solid #e2e8f0; }
                        .tab { flex: 1; text-align: center; padding: 10px; font-size: 14px; font-weight: 600; color: #64748b; cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -2px; }
                        .tab.active { color: #2563eb; border-bottom: 2px solid #2563eb; }
                        .tab:hover:not(.active) { color: #334155; }

                        label { display: block; font-size: 13px; font-weight: 600; color: #475569; margin-bottom: 6px; }
                        input { width: 100%; padding: 11px 12px; border: 1px solid #cbd5e1; border-radius: 8px; font-size: 14px; margin-bottom: 16px; }
                        input:focus { outline: none; border-color: #2563eb; }
                        
                        .btn-submit { width: 100%; padding: 12px; background: #2563eb; color: white; border: none; border-radius: 8px; font-size: 14px; font-weight: 600; cursor: pointer; }
                        .btn-submit:hover { background: #1d4ed8; }
                        
                        .quick-box { margin-top: 22px; padding-top: 18px; border-top: 1px solid #f1f5f9; }
                        .quick-label { font-size: 12px; color: #64748b; font-weight: 600; margin-bottom: 10px; text-align: center; }
                        .quick-grid { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 8px; }
                        .btn-quick { padding: 8px; font-size: 12px; font-weight: 600; border: 1px solid #cbd5e1; background: #f8fafc; color: #334155; border-radius: 6px; cursor: pointer; }
                        .btn-quick:hover { background: #e2e8f0; }
                        
                        .err-msg { background: #fef2f2; color: #991b1b; border: 1px solid #fecaca; padding: 10px; border-radius: 6px; font-size: 13px; margin-bottom: 14px; display: none; }
                        .success-msg { background: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; padding: 10px; border-radius: 6px; font-size: 13px; margin-bottom: 14px; display: none; }
                    </style>
                </head>
                <body>
                    <div class="login-card">
                        <div class="title">Shopper Portal</div>
                        <div class="subtitle">Join the live real-time inventory network</div>
                        
                        <a href="/admin-login" class="admin-link">Are you an Administrator? Click here.</a>

                        <div class="tab-container">
                            <div id="tabLogin" class="tab active" onclick="switchTab('login')">Sign In</div>
                            <div id="tabRegister" class="tab" onclick="switchTab('register')">Create Account</div>
                        </div>

                        <div id="errBox" class="err-msg"></div>
                        <div id="successBox" class="success-msg"></div>

                        <label>Username</label>
                        <input type="text" id="userInput" placeholder="Choose a username">

                        <label>Password</label>
                        <input type="password" id="passInput" placeholder="Enter password" onkeydown="if(event.key==='Enter') submitForm()">

                        <button id="submitBtn" class="btn-submit" onclick="submitForm()">Sign In</button>

                        <div class="quick-box">
                            <div class="quick-label">1-Click Demo Accounts (Open 2 Tabs to Test Sync)</div>
                            <div class="quick-grid">
                                <button class="btn-quick" onclick="quickLogin('Alice', 'pass123')">User 1: Alice</button>
                                <button class="btn-quick" onclick="quickLogin('Bob', 'pass123')">User 2: Bob</button>
                                <button class="btn-quick" onclick="quickLogin('Charlie', 'pass123')">User 3: Charlie</button>
                            </div>
                        </div>
                    </div>

                    <script>
                        let currentMode = 'login';

                        function switchTab(mode) {
                            currentMode = mode;
                            document.getElementById('tabLogin').className = mode === 'login' ? 'tab active' : 'tab';
                            document.getElementById('tabRegister').className = mode === 'register' ? 'tab active' : 'tab';
                            document.getElementById('submitBtn').innerHTML = mode === 'login' ? 'Sign In' : 'Create Account';
                            document.getElementById('errBox').style.display = 'none';
                            document.getElementById('successBox').style.display = 'none';
                        }

                        function quickLogin(u, p) {
                            switchTab('login');
                            document.getElementById('userInput').value = u;
                            document.getElementById('passInput').value = p;
                            submitForm();
                        }

                        async function submitForm() {
                            const u = document.getElementById('userInput').value.trim();
                            const p = document.getElementById('passInput').value.trim();
                            const errBox = document.getElementById('errBox');
                            const successBox = document.getElementById('successBox');
                            
                            errBox.style.display = 'none';
                            successBox.style.display = 'none';

                            if (!u || !p) {
                                errBox.style.display = 'block';
                                errBox.innerHTML = 'Please enter both username and password.';
                                return;
                            }

                            const res = await fetch('/api/login?role=user&action=' + currentMode + '&user=' + encodeURIComponent(u) + '&pass=' + encodeURIComponent(p));
                            const data = await res.json();

                            if (data.status === 'success') {
                                sessionStorage.setItem('mallUser', data.username);
                                sessionStorage.setItem('mallSpent', data.totalSpent.toFixed(2));
                                sessionStorage.setItem('mallBought', data.itemsBought);
                                
                                if (currentMode === 'register') {
                                    successBox.style.display = 'block';
                                    successBox.innerHTML = 'Account created successfully! Redirecting...';
                                    setTimeout(function() { window.location.href = '/'; }, 1200);
                                } else {
                                    window.location.href = '/';
                                }
                            } else {
                                errBox.style.display = 'block';
                                errBox.innerHTML = data.message;
                            }
                        }
                    </script>
                </body>
                </html>
                """;

            byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }
    
    // Dedicated Admin Login Page UI
    static class AdminLoginFrontendHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String html = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <title>Admin Portal | Grand Mall</title>
                    <style>
                        * { box-sizing: border-box; }
                        body { font-family: 'Segoe UI', sans-serif; background: #0f172a; color: #1e293b; margin: 0; display: flex; justify-content: center; align-items: center; min-height: 100vh; }
                        .login-card { background: #ffffff; width: 100%; max-width: 420px; padding: 32px; border-radius: 14px; border: 1px solid #1e293b; box-shadow: 0 10px 25px rgba(0,0,0,0.5); }
                        .title { font-size: 22px; font-weight: 700; color: #0f172a; margin-bottom: 6px; text-align: center; }
                        .subtitle { font-size: 13px; color: #64748b; text-align: center; margin-bottom: 24px; }
                        
                        /* Tabs */
                        .tab-container { display: flex; margin-bottom: 24px; border-bottom: 2px solid #e2e8f0; }
                        .tab { flex: 1; text-align: center; padding: 10px; font-size: 14px; font-weight: 600; color: #64748b; cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -2px; }
                        .tab.active { color: #0f172a; border-bottom: 2px solid #0f172a; }
                        .tab:hover:not(.active) { color: #334155; }

                        label { display: block; font-size: 13px; font-weight: 600; color: #475569; margin-bottom: 6px; }
                        input { width: 100%; padding: 11px 12px; border: 1px solid #cbd5e1; border-radius: 8px; font-size: 14px; margin-bottom: 16px; }
                        input:focus { outline: none; border-color: #0f172a; }
                        
                        .btn-submit { width: 100%; padding: 12px; background: #0f172a; color: white; border: none; border-radius: 8px; font-size: 14px; font-weight: 600; cursor: pointer; }
                        .btn-submit:hover { background: #334155; }
                        
                        .err-msg { background: #fef2f2; color: #991b1b; border: 1px solid #fecaca; padding: 10px; border-radius: 6px; font-size: 13px; margin-bottom: 14px; display: none; }
                        .success-msg { background: #f0fdf4; color: #166534; border: 1px solid #bbf7d0; padding: 10px; border-radius: 6px; font-size: 13px; margin-bottom: 14px; display: none; }
                        .back-link { display: block; text-align: center; margin-top: 20px; font-size: 12px; color: #64748b; text-decoration: none; }
                        .back-link:hover { text-decoration: underline; }
                    </style>
                </head>
                <body>
                    <div class="login-card">
                        <div class="title">Administrator Access</div>
                        <div class="subtitle">Secure portal for mall managers</div>

                        <div class="tab-container">
                            <div id="tabLogin" class="tab active" onclick="switchTab('login')">Admin Login</div>
                            <div id="tabRegister" class="tab" onclick="switchTab('register')">New Admin</div>
                        </div>

                        <div id="errBox" class="err-msg"></div>
                        <div id="successBox" class="success-msg"></div>

                        <label>Admin Username</label>
                        <input type="text" id="userInput" placeholder="Admin username (e.g., admin)">

                        <label>Password</label>
                        <input type="password" id="passInput" placeholder="Enter password (e.g., admin123)" onkeydown="if(event.key==='Enter') submitForm()">

                        <button id="submitBtn" class="btn-submit" onclick="submitForm()">Secure Login</button>
                        
                        <a href="/login" class="back-link">← Back to Shopper Login</a>
                    </div>

                    <script>
                        let currentMode = 'login';

                        function switchTab(mode) {
                            currentMode = mode;
                            document.getElementById('tabLogin').className = mode === 'login' ? 'tab active' : 'tab';
                            document.getElementById('tabRegister').className = mode === 'register' ? 'tab active' : 'tab';
                            document.getElementById('submitBtn').innerHTML = mode === 'login' ? 'Secure Login' : 'Register Admin';
                            document.getElementById('errBox').style.display = 'none';
                            document.getElementById('successBox').style.display = 'none';
                        }

                        async function submitForm() {
                            const u = document.getElementById('userInput').value.trim();
                            const p = document.getElementById('passInput').value.trim();
                            const errBox = document.getElementById('errBox');
                            const successBox = document.getElementById('successBox');
                            
                            errBox.style.display = 'none';
                            successBox.style.display = 'none';

                            if (!u || !p) {
                                errBox.style.display = 'block';
                                errBox.innerHTML = 'Please enter both username and password.';
                                return;
                            }

                            const res = await fetch('/api/login?role=admin&action=' + currentMode + '&user=' + encodeURIComponent(u) + '&pass=' + encodeURIComponent(p));
                            const data = await res.json();

                            if (data.status === 'success') {
                                sessionStorage.setItem('mallAdminUser', data.username);
                                
                                if (currentMode === 'register') {
                                    successBox.style.display = 'block';
                                    successBox.innerHTML = 'Admin account created! Redirecting...';
                                    setTimeout(function() { window.location.href = '/admin'; }, 1200);
                                } else {
                                    window.location.href = '/admin';
                                }
                            } else {
                                errBox.style.display = 'block';
                                errBox.innerHTML = data.message;
                            }
                        }
                    </script>
                </body>
                </html>
                """;

            byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    // Admin Console UI (Live-Synced)
    static class AdminFrontendHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String html = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <title>Admin Console | Grand Mall</title>
                    <style>
                        * { box-sizing: border-box; }
                        body { font-family: 'Segoe UI', sans-serif; background-color: #f8fafc; color: #1e293b; margin: 0; }
                        .navbar { background: #ffffff; border-bottom: 1px solid #e2e8f0; padding: 16px 32px; display: flex; justify-content: space-between; align-items: center; position: sticky; top: 0; z-index: 10; }
                        .brand { font-size: 20px; font-weight: 700; color: #0f172a; display: flex; align-items: center; gap: 10px; }
                        .live-dot { width: 10px; height: 10px; background: #16a34a; border-radius: 50%; display: inline-block; }
                        .nav-actions { display: flex; gap: 12px; align-items: center; }
                        .admin-badge { font-size: 13px; font-weight: 600; color: #475569; margin-right: 10px; }
                        .btn { padding: 8px 16px; border-radius: 6px; font-weight: 600; font-size: 13px; text-decoration: none; cursor: pointer; border: 1px solid transparent; }
                        .btn-outline { border-color: #cbd5e1; color: #334155; background: white; }
                        .btn-outline:hover { background: #f1f5f9; }
                        .btn-primary { background: #2563eb; color: white; }
                        .btn-primary:hover { background: #1d4ed8; }
                        .main { max-width: 1100px; margin: 28px auto; padding: 0 20px; }
                        .summary-bar { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; margin-bottom: 20px; }
                        .summary-card { background: #1e293b; color: white; padding: 20px; border-radius: 10px; }
                        .summary-label { font-size: 12px; text-transform: uppercase; color: #94a3b8; }
                        .summary-val { font-size: 26px; font-weight: 700; margin-top: 6px; }
                        .orders-feed { background: #eff6ff; border: 1px solid #bfdbfe; color: #1e40af; padding: 14px 18px; border-radius: 10px; margin-bottom: 24px; font-size: 13px; }
                        .shop-card { background: #ffffff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 24px; margin-bottom: 24px; box-shadow: 0 1px 3px rgba(0,0,0,0.04); }
                        .shop-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 18px; padding-bottom: 12px; border-bottom: 1px solid #f1f5f9; }
                        .shop-title { font-size: 20px; font-weight: 700; color: #0f172a; }
                        .rank-badge { background: #eff6ff; color: #1d4ed8; padding: 6px 12px; border-radius: 20px; font-size: 13px; font-weight: 600; }
                        .stats-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; margin-bottom: 20px; }
                        .stat-box { background: #f8fafc; padding: 14px; border-radius: 8px; border: 1px solid #e2e8f0; }
                        .stat-label { font-size: 12px; color: #64748b; font-weight: 600; }
                        .stat-value { font-size: 17px; font-weight: 700; margin-top: 4px; color: #0f172a; }
                        .pos { color: #16a34a; }
                        .neg { color: #dc2626; }
                        table { width: 100%; border-collapse: collapse; font-size: 14px; }
                        th, td { padding: 12px; text-align: left; border-bottom: 1px solid #f1f5f9; }
                        th { color: #64748b; font-weight: 600; background: #f8fafc; }
                        .stock-pill { padding: 3px 8px; border-radius: 12px; font-size: 12px; font-weight: 600; }
                        .in-stock { background: #dcfce7; color: #15803d; }
                        .out-stock { background: #fee2e2; color: #b91c1c; }
                    </style>
                </head>
                <body>
                    <div class="navbar">
                        <div class="brand"><span class="live-dot"></span> Grand Mall Admin Console</div>
                        <div class="nav-actions">
                            <span class="admin-badge" id="adminBadge">Logged in as Admin</span>
                            <a href="/" class="btn btn-primary">Storefront</a>
                            <button class="btn btn-outline" onclick="logoutAdmin()">Logout</button>
                        </div>
                    </div>

                    <div class="main">
                        <div class="summary-bar" id="summaryBar"></div>
                        <div class="orders-feed" id="ordersFeed"><strong>Live User Activity Feed:</strong> Waiting for customer orders...</div>
                        <div id="dashboardArea">Loading analytics...</div>
                    </div>

                    <script>
                        var loggedInAdmin = sessionStorage.getItem('mallAdminUser');
                        if (!loggedInAdmin) {
                            window.location.href = '/admin-login';
                        } else {
                            document.getElementById('adminBadge').innerText = 'Admin: ' + loggedInAdmin;
                        }

                        function logoutAdmin() {
                            sessionStorage.removeItem('mallAdminUser');
                            window.location.href = '/admin-login';
                        }

                        var adminKnownVersion = -1;

                        async function loadDashboard() {
                            const response = await fetch('/api/admin');
                            const data = await response.json();
                            adminKnownVersion = data.version;
                            
                            document.getElementById('summaryBar').innerHTML =
                                '<div class="summary-card">' +
                                    '<div class="summary-label">Total Mall Revenue</div>' +
                                    '<div class="summary-val">USD ' + data.mallTotalRevenue.toFixed(2) + '</div>' +
                                '</div>' +
                                '<div class="summary-card">' +
                                    '<div class="summary-label">Total Units Sold Across Mall</div>' +
                                    '<div class="summary-val">' + data.mallTotalSold + ' Units</div>' +
                                '</div>' +
                                '<div class="summary-card">' +
                                    '<div class="summary-label">Top Performing Shop</div>' +
                                    '<div class="summary-val">' + (data.shops.length > 0 ? data.shops[0].name : 'N/A') + '</div>' +
                                '</div>';

                            if (data.recentOrders && data.recentOrders.length > 0) {
                                document.getElementById('ordersFeed').innerHTML =
                                    '<strong>Recent Live Customer Purchases:</strong><br>• ' + data.recentOrders.join('<br>• ');
                            }

                            const dash = document.getElementById('dashboardArea');
                            dash.innerHTML = '';

                            data.shops.forEach(function(shop) {
                                const growthClass = shop.growth >= 0 ? 'pos' : 'neg';
                                const growthSign = shop.growth >= 0 ? '+' : '';
                                
                                let tableRows = '';
                                shop.inventory.forEach(function(item) {
                                    const pillClass = item.stock > 0 ? 'in-stock' : 'out-stock';
                                    const pillText = item.stock > 0 ? item.stock + ' available' : 'Out of stock';
                                    tableRows += '<tr>' +
                                        '<td><strong>' + item.name + '</strong></td>' +
                                        '<td>USD ' + item.price.toFixed(2) + '</td>' +
                                        '<td><span class="stock-pill ' + pillClass + '">' + pillText + '</span></td>' +
                                        '<td>' + item.sold + ' units</td>' +
                                        '<td><strong>USD ' + item.revenue.toFixed(2) + '</strong></td>' +
                                    '</tr>';
                                });

                                dash.innerHTML += '<div class="shop-card">' +
                                    '<div class="shop-header">' +
                                        '<div class="shop-title">' + shop.name + '</div>' +
                                        '<div class="rank-badge">Revenue Rank #' + shop.rank + ' of ' + data.totalShops + '</div>' +
                                    '</div>' +
                                    '<div class="stats-grid">' +
                                        '<div class="stat-box">' +
                                            '<div class="stat-label">Shop Revenue</div>' +
                                            '<div class="stat-value">USD ' + shop.currentRevenue.toFixed(2) + '</div>' +
                                        '</div>' +
                                        '<div class="stat-box">' +
                                            '<div class="stat-label">vs Last Year (USD ' + shop.prevYearRevenue.toFixed(2) + ')</div>' +
                                            '<div class="stat-value ' + growthClass + '">' + growthSign + shop.growth.toFixed(1) + '%</div>' +
                                        '</div>' +
                                        '<div class="stat-box">' +
                                            '<div class="stat-label">Best Seller</div>' +
                                            '<div class="stat-value" style="font-size:14px;">' + shop.highestSold + '</div>' +
                                        '</div>' +
                                        '<div class="stat-box">' +
                                            '<div class="stat-label">Lowest Seller</div>' +
                                            '<div class="stat-value" style="font-size:14px;">' + shop.lowestSold + '</div>' +
                                        '</div>' +
                                    '</div>' +
                                    '<table>' +
                                        '<thead><tr><th>Product</th><th>Unit Price</th><th>Stock Status</th><th>Units Sold</th><th>Total Sales</th></tr></thead>' +
                                        '<tbody>' + tableRows + '</tbody>' +
                                    '</table>' +
                                '</div>';
                            });
                        }

                        async function pollAdminSync() {
                            try {
                                const res = await fetch('/api/sync');
                                const data = await res.json();
                                if (adminKnownVersion !== -1 && data.version !== adminKnownVersion) {
                                    await loadDashboard();
                                }
                            } catch (e) {}
                        }

                        window.onload = function() {
                            loadDashboard();
                            setInterval(pollAdminSync, 1000);
                        };
                    </script>
                </body>
                </html>
                """;

            byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    // Storefront UI
    static class FrontendHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String html = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <title>Grand Mall Storefront</title>
                    <style>
                        * { box-sizing: border-box; }
                        body { font-family: 'Segoe UI', sans-serif; background-color: #f8fafc; color: #1e293b; margin: 0; }
                        .navbar { background: #ffffff; border-bottom: 1px solid #e2e8f0; padding: 14px 32px; display: flex; justify-content: space-between; align-items: center; }
                        .brand { font-size: 20px; font-weight: 700; color: #0f172a; display: flex; align-items: center; gap: 10px; }
                        .live-dot { width: 10px; height: 10px; background: #16a34a; border-radius: 50%; display: inline-block; }
                        .nav-right { display: flex; align-items: center; gap: 12px; }
                        .user-pill { background: #eff6ff; color: #1e40af; border: 1px solid #bfdbfe; padding: 6px 14px; border-radius: 20px; font-size: 13px; font-weight: 600; }
                        .admin-link { background: #0f172a; color: white; padding: 8px 14px; border-radius: 6px; text-decoration: none; font-size: 13px; font-weight: 600; }
                        .btn-logout { background: #f1f5f9; color: #475569; border: 1px solid #cbd5e1; padding: 7px 12px; border-radius: 6px; font-size: 13px; font-weight: 600; cursor: pointer; }
                        .sync-banner { max-width: 1050px; margin: 18px auto 0; padding: 12px 20px; background: #ecfdf5; border: 1px solid #a7f3d0; color: #065f46; border-radius: 10px; font-size: 13px; font-weight: 600; display: flex; justify-content: space-between; align-items: center; }
                        .main { max-width: 1050px; margin: 20px auto 32px; padding: 0 20px; display: grid; grid-template-columns: 1fr 1fr; gap: 24px; }
                        .card { background: #ffffff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 24px; box-shadow: 0 1px 3px rgba(0,0,0,0.04); }
                        h2 { margin-top: 0; font-size: 18px; color: #0f172a; border-bottom: 1px solid #f1f5f9; padding-bottom: 12px; margin-bottom: 16px; }
                        label { display: block; font-size: 13px; font-weight: 600; color: #475569; margin-bottom: 6px; margin-top: 12px; }
                        select, input { width: 100%; padding: 10px 12px; border: 1px solid #cbd5e1; border-radius: 8px; font-size: 14px; background: #fff; color: #0f172a; margin-bottom: 14px; }
                        select:focus, input:focus { outline: none; border-color: #2563eb; }
                        .btn { width: 100%; padding: 11px; border: none; border-radius: 8px; font-size: 14px; font-weight: 600; cursor: pointer; }
                        .btn-primary { background: #2563eb; color: white; }
                        .btn-primary:hover { background: #1d4ed8; }
                        .btn-buy { background: #16a34a; color: white; margin-top: 12px; padding: 10px 16px; width: auto; display: inline-block; }
                        .btn-buy:hover { background: #15803d; }
                        .btn-alt { background: #0f172a; color: white; padding: 7px 14px; font-size: 12px; border-radius: 6px; border: none; cursor: pointer; margin-right: 6px; margin-top: 8px; }
                        .btn-alt:hover { background: #334155; }
                        .result-box { margin-top: 16px; padding: 16px; border-radius: 8px; display: none; font-size: 14px; line-height: 1.5; }
                        .res-ok { background: #f0fdf4; border: 1px solid #bbf7d0; color: #166534; }
                        .res-out { background: #fef2f2; border: 1px solid #fecaca; color: #991b1b; }
                        .alt-panel { background: #fffbeb; border: 1px solid #fde68a; color: #92400e; padding: 12px; border-radius: 6px; margin-top: 10px; }
                        .rec-item { background: #f8fafc; border: 1px solid #e2e8f0; padding: 12px; border-radius: 8px; margin-bottom: 10px; font-size: 13px; color: #334155; }
                        .rec-item strong { display: block; color: #0f172a; margin-bottom: 4px; font-size: 14px; }
                    </style>
                </head>
                <body>
                    <div class="navbar">
                        <div class="brand"><span class="live-dot"></span> Grand Mall Storefront</div>
                        <div class="nav-right">
                            <div id="userBadge" class="user-pill">Signed in</div>
                            <a href="/admin" class="admin-link">Admin Console</a>
                            <button class="btn-logout" onclick="logoutUser()">Switch User / Logout</button>
                        </div>
                    </div>

                    <div class="sync-banner" id="liveBanner">
                        <span id="liveEventText">Live Multi-User Inventory Sync Active — Changes by any user update here automatically.</span>
                    </div>

                    <div class="main">
                        <div class="card">
                            <h2>Find & Buy Products</h2>
                            <label>Select Store:</label>
                            <select id="shopSelect" onchange="if(document.getElementById('itemInput').value.trim()) searchItem()">
                                <option value="Fashion Hub">Fashion Hub</option>
                                <option value="Style Icon">Style Icon</option>
                                <option value="Tech World">Tech World</option>
                                <option value="Gadget Guru">Gadget Guru</option>
                            </select>

                            <label>Product Name:</label>
                            <input type="text" id="itemInput" placeholder="Try: jeans, shirt, jacket, mouse, charger..." onkeydown="if(event.key==='Enter') searchItem()">

                            <button class="btn-primary btn" onclick="searchItem()">Search Store</button>

                            <div id="resultArea" class="result-box"></div>
                        </div>

                        <div class="card">
                            <h2>Smart Budget Assistant</h2>
                            <label>Your Budget or Gift Card Amount (USD):</label>
                            <input type="number" id="budgetInput" value="100" min="15" max="500" onkeydown="if(event.key==='Enter') runAlgorithms()">
                            <button class="btn-primary btn" onclick="runAlgorithms()">Update Recommendations</button>
                            <div id="algoResultArea" style="margin-top: 16px;"></div>
                        </div>
                    </div>

                    <script>
                        var loggedInUser = sessionStorage.getItem('mallUser');
                        if (!loggedInUser) {
                            window.location.href = '/login';
                        }

                        var knownStateVersion = -1;
                        var currentShopName = '';
                        var currentMatchedItem = '';
                        var currentAltShops = [];

                        function updateHeaderBadge(spent, bought) {
                            document.getElementById('userBadge').innerHTML =
                                'User: ' + loggedInUser + ' | My Purchases: ' + bought + ' (USD ' + Number(spent).toFixed(2) + ')';
                        }

                        function logoutUser() {
                            sessionStorage.removeItem('mallUser');
                            window.location.href = '/login';
                        }

                        async function searchItem() {
                            const shop = document.getElementById('shopSelect').value;
                            const item = document.getElementById('itemInput').value.trim();
                            const resultArea = document.getElementById('resultArea');
                            if (!item) {
                                resultArea.style.display = 'block';
                                resultArea.className = 'result-box res-out';
                                resultArea.innerHTML = 'Please enter a product name to search.';
                                return;
                            }

                            resultArea.style.display = 'block';

                            try {
                                const res = await fetch('/api/search?shop=' + encodeURIComponent(shop) + '&item=' + encodeURIComponent(item));
                                const data = await res.json();

                                currentShopName = shop;
                                currentMatchedItem = data.matchedItem || '';
                                currentAltShops = data.alternatives || [];

                                if (data.status === 'success') {
                                    resultArea.className = 'result-box res-ok';
                                    resultArea.innerHTML =
                                        '<div style="font-size:16px;font-weight:700;">' + data.matchedItem + ' - USD ' + data.price.toFixed(2) + '</div>' +
                                        '<div>In Stock at <strong>' + shop + '</strong> (<strong>' + data.quantity + '</strong> available right now)</div>' +
                                        '<button class="btn-buy btn" onclick="buyCurrentProduct()">Buy Now as ' + loggedInUser + ' (1 Unit)</button>';
                                } else if (data.status === 'out_of_stock') {
                                    resultArea.className = 'result-box res-out';
                                    let html = '<div style="font-size:16px;font-weight:700;">' + data.matchedItem + ' is Out of Stock</div>' +
                                               '<div>Unavailable at <strong>' + shop + '</strong>. Next Restock: <strong>' + data.restock + '</strong></div>';
                                    
                                    if (currentAltShops.length > 0) {
                                        html += '<div class="alt-panel"><strong>Available Right Now At Nearby Stores:</strong><br>';
                                        for (let i = 0; i < currentAltShops.length; i++) {
                                            html += '<button class="btn-alt btn" onclick="buyFromAltShop(' + i + ')">Buy from ' + currentAltShops[i] + '</button>';
                                        }
                                        html += '</div>';
                                    }
                                    resultArea.innerHTML = html;
                                } else {
                                    resultArea.className = 'result-box res-out';
                                    resultArea.innerHTML = '<strong>Not Found:</strong> ' + data.message;
                                }
                            } catch (err) {
                                resultArea.className = 'result-box res-out';
                                resultArea.innerHTML = 'Error communicating with server.';
                            }
                        }

                        async function buyCurrentProduct() {
                            await executePurchase(currentShopName, currentMatchedItem);
                        }

                        async function buyFromAltShop(index) {
                            const targetShop = currentAltShops[index];
                            document.getElementById('shopSelect').value = targetShop;
                            document.getElementById('itemInput').value = currentMatchedItem;
                            await executePurchase(targetShop, currentMatchedItem);
                        }

                        async function executePurchase(shopName, itemName) {
                            const res = await fetch('/api/buy?shop=' + encodeURIComponent(shopName) + '&item=' + encodeURIComponent(itemName) + '&user=' + encodeURIComponent(loggedInUser));
                            const data = await res.json();

                            if (data.status === 'success') {
                                knownStateVersion = data.version;
                                updateHeaderBadge(data.userSpent, data.userBought);
                                document.getElementById('liveEventText').innerHTML =
                                    'LIVE UPDATE: You (' + loggedInUser + ') just purchased 1x ' + data.item + ' from ' + data.shop + ' — ' + data.remainingStock + ' left in stock!';
                                await searchItem();
                                await runAlgorithms();
                            } else {
                                alert(data.message);
                                await searchItem();
                            }
                        }

                        async function runAlgorithms() {
                            const budget = document.getElementById('budgetInput').value || 100;
                            const area = document.getElementById('algoResultArea');

                            try {
                                const res = await fetch('/api/algorithms?budget=' + encodeURIComponent(budget));
                                const data = await res.json();

                                const greedyHtml = data.greedy.length > 0 ? data.greedy.join('<br>- ') : 'Budget too low.';
                                const dpHtml = data.dpItems.length > 0 ? data.dpItems.join('<br>- ') : 'Budget too low.';
                                const btHtml = data.backtracking.length > 0 ? data.backtracking.join('<br>- ') : 'No exact USD ' + data.budget + ' bundles found (Try 100, 120, or 145).';

                                area.innerHTML =
                                    '<div class="rec-item"><strong>Single Item Matching Your Budget</strong>' + data.binarySearch + '</div>' +
                                    '<div class="rec-item"><strong>Most Items You Can Buy</strong>- ' + greedyHtml + '</div>' +
                                    '<div class="rec-item"><strong>Best-Selling Items Bundle</strong>- ' + dpHtml + '</div>' +
                                    '<div class="rec-item"><strong>Exact Gift Card Bundles (Zero Balance Left)</strong>- ' + btHtml + '</div>';
                            } catch (err) {
                                area.innerHTML = 'Unable to load recommendations.';
                            }
                        }

                        async function pollLiveSync() {
                            try {
                                const res = await fetch('/api/sync?user=' + encodeURIComponent(loggedInUser));
                                const data = await res.json();

                                updateHeaderBadge(data.userSpent, data.userBought);

                                if (knownStateVersion === -1) {
                                    knownStateVersion = data.version;
                                    document.getElementById('liveEventText').innerHTML = 'Live Feed: ' + data.lastEvent;
                                } else if (data.version !== knownStateVersion) {
                                    knownStateVersion = data.version;
                                    document.getElementById('liveEventText').innerHTML = 'LIVE UPDATE: ' + data.lastEvent;

                                    if (document.getElementById('itemInput').value.trim() !== '') {
                                        await searchItem();
                                    }
                                    await runAlgorithms();
                                }
                            } catch (e) {}
                        }

                        window.onload = function() {
                            updateHeaderBadge(sessionStorage.getItem('mallSpent') || 0, sessionStorage.getItem('mallBought') || 0);
                            runAlgorithms();
                            pollLiveSync();
                            setInterval(pollLiveSync, 1000);
                        };
                    </script>
                </body>
                </html>
                """;

            byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }
}