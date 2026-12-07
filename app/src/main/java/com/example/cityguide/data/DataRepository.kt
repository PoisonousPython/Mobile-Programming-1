package com.example.cityguide.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/**
 * The application's data layer.
 *
 * Per the project requirements the data may simply live in ArrayLists; this
 * implementation goes one step further and keeps those ArrayLists persisted
 * as JSON in SharedPreferences so that:
 *   - user-added places, reviews and favorites survive process death,
 *   - favorited places can be viewed OFFLINE (no network/server needed).
 *
 * It also contains the preloaded test data (users, venues, events, reviews)
 * required to make the evaluation process faster.
 */
object DataRepository {

    private const val PREFS_NAME = "city_guide_prefs"
    private const val KEY_USERS = "users_json"
    private const val KEY_PLACES = "places_json"
    private const val KEY_REVIEWS = "reviews_json"
    private const val KEY_FAVORITES = "favorites_json"
    private const val KEY_SESSION = "session_user"
    private const val KEY_SHARE_LOCATION = "share_location"

    private lateinit var prefs: SharedPreferences

    /** In-memory "database tables". */
    val users = ArrayList<User>()
    val places = ArrayList<Place>()
    val reviews = ArrayList<Review>()

    /** username -> set of favorited place ids (persisted for offline use). */
    private val favorites = HashMap<String, HashSet<String>>()

    /** Currently logged-in user, restored from the persisted session. */
    var currentUser: User? = null
        private set

    /** Simple preference the user can toggle on the Profile screen. */
    var shareLocation: Boolean = true
        private set

    /** Must be called once from CityGuideApp.onCreate before any UI runs. */
    fun init(context: Context) {
        if (this::prefs.isInitialized) return
        prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        loadAll()
        if (users.isEmpty()) seedTestData()
        restoreSession()
    }

    // ------------------------------------------------------------------
    // Authentication
    // ------------------------------------------------------------------

    /** Registers a new user. Returns false when the username already exists. */
    fun register(username: String, password: String): Boolean {
        val name = username.trim()
        if (name.length < 3) return false
        if (users.any { it.username.equals(name, ignoreCase = true) }) return false
        val user = User(
            id = UUID.randomUUID().toString(),
            username = name,
            passwordHash = hash(password),
            createdAt = System.currentTimeMillis()
        )
        users.add(user)
        persistUsers()
        currentUser = user
        persistSession()
        return true
    }

    /** Verifies credentials and opens a session. */
    fun login(username: String, password: String): Boolean {
        val user = users.firstOrNull {
            it.username.equals(username.trim(), ignoreCase = true) &&
                it.passwordHash == hash(password)
        } ?: return false
        currentUser = user
        persistSession()
        return true
    }

    /** Closes the session. */
    fun logout() {
        currentUser = null
        persistSession()
    }

    private fun restoreSession() {
        val name = prefs.getString(KEY_SESSION, null)
        currentUser = users.firstOrNull { it.username == name }
        shareLocation = prefs.getBoolean(KEY_SHARE_LOCATION, true)
    }

    fun setShareLocation(enabled: Boolean) {
        shareLocation = enabled
        prefs.edit().putBoolean(KEY_SHARE_LOCATION, enabled).apply()
    }

    /** SHA-256 password hashing. */
    private fun hash(password: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(password.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    // ------------------------------------------------------------------
    // Places
    // ------------------------------------------------------------------

    fun placeById(id: String): Place? = places.firstOrNull { it.id == id }

    /** Adds a new point of interest contributed by the logged-in user. */
    fun addPlace(place: Place) {
        places.add(place)
        persistPlaces()
    }

    /** Deletes a place together with its reviews and favorite references. */
    fun deletePlace(placeId: String) {
        places.removeAll { it.id == placeId }
        reviews.removeAll { it.placeId == placeId }
        favorites.values.forEach { it.remove(placeId) }
        persistPlaces()
        persistReviews()
        persistFavorites()
    }

    /** All places added by one user (the "My Places" tab). */
    fun placesByUser(username: String): List<Place> =
        places.filter { it.addedBy == username }.sortedByDescending { it.createdAt }

    /** Places favorited by [username]; works fully offline. */
    fun favoritePlaces(username: String = currentUser?.username.orEmpty()): List<Place> {
        val ids = favorites[username] ?: emptySet()
        return places.filter { ids.contains(it.id) }
    }

    fun isFavorite(placeId: String): Boolean {
        val user = currentUser ?: return false
        return favorites[user.username]?.contains(placeId) == true
    }

    /** Toggles the favorite flag; returns the new state. */
    fun toggleFavorite(placeId: String): Boolean {
        val user = currentUser ?: return false
        val set = favorites.getOrPut(user.username) { HashSet() }
        val nowFavorite = if (set.contains(placeId)) {
            set.remove(placeId); false
        } else {
            set.add(placeId); true
        }
        persistFavorites()
        return nowFavorite
    }

    /** Combined text + category filter used by the Explore screen. */
    fun visiblePlaces(category: Category?, query: String): List<Place> {
        val q = query.trim().lowercase()
        return places.filter { place ->
            val matchesCategory = category == null || place.category == category
            val matchesQuery = q.isEmpty() ||
                place.name.lowercase().contains(q) ||
                place.description.lowercase().contains(q) ||
                place.category.displayName.lowercase().contains(q)
            matchesCategory && matchesQuery
        }
    }

    // ------------------------------------------------------------------
    // Reviews
    // ------------------------------------------------------------------

    /** Newest-first reviews of one place. */
    fun reviewsFor(placeId: String): List<Review> =
        reviews.filter { it.placeId == placeId }.sortedByDescending { it.createdAt }

    fun reviewCount(placeId: String): Int = reviews.count { it.placeId == placeId }

    /** Average of all 1-5 ratings, or null when nobody rated yet. */
    fun averageRating(placeId: String): Float? {
        val list = reviews.filter { it.placeId == placeId }
        if (list.isEmpty()) return null
        return (list.sumOf { it.rating.toDouble() } / list.size).toFloat()
    }

    /** All reviews written by one user (shown on the Profile screen). */
    fun reviewsByUser(username: String): List<Review> =
        reviews.filter { it.username == username }.sortedByDescending { it.createdAt }

    /**
     * Submits a review; if the user already reviewed this place the existing
     * review is updated (upsert) instead of creating a duplicate.
     */
    fun addOrUpdateReview(placeId: String, rating: Int, comment: String): Review? {
        val user = currentUser ?: return null
        val existing = reviews.firstOrNull {
            it.placeId == placeId && it.username == user.username
        }
        return if (existing != null) {
            existing.rating = rating
            existing.comment = comment.trim()
            existing.createdAt = System.currentTimeMillis()
            persistReviews()
            existing
        } else {
            val review = Review(
                id = UUID.randomUUID().toString(),
                placeId = placeId,
                username = user.username,
                rating = rating,
                comment = comment.trim(),
                createdAt = System.currentTimeMillis()
            )
            reviews.add(review)
            persistReviews()
            review
        }
    }

    // ------------------------------------------------------------------
    // Persistence helpers (JSON <-> SharedPreferences)
    // ------------------------------------------------------------------

    private fun loadAll() {
        parseArray(prefs.getString(KEY_USERS, null)) { users.add(User.fromJson(it)) }
        parseArray(prefs.getString(KEY_PLACES, null)) { places.add(Place.fromJson(it)) }
        parseArray(prefs.getString(KEY_REVIEWS, null)) { reviews.add(Review.fromJson(it)) }
        val favJson = prefs.getString(KEY_FAVORITES, null)
        if (!favJson.isNullOrEmpty()) {
            try {
                val obj = JSONObject(favJson)
                obj.keys().forEach { user ->
                    val ids = HashSet<String>()
                    val arr = obj.optJSONArray(user)
                    if (arr != null) for (i in 0 until arr.length()) ids.add(arr.getString(i))
                    favorites[user] = ids
                }
            } catch (_: Exception) { /* corrupted data: start fresh */ }
        }
    }

    private inline fun parseArray(json: String?, block: (JSONObject) -> Unit) {
        if (json.isNullOrEmpty()) return
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) block(arr.getJSONObject(i))
        } catch (_: Exception) { /* corrupted data: start fresh */ }
    }

    private fun persistUsers() = persistArray(KEY_USERS) { users.forEach { put(it.toJson()) } }
    private fun persistPlaces() = persistArray(KEY_PLACES) { places.forEach { put(it.toJson()) } }
    private fun persistReviews() = persistArray(KEY_REVIEWS) { reviews.forEach { put(it.toJson()) } }

    private inline fun persistArray(key: String, block: JSONArray.() -> Unit) {
        val arr = JSONArray()
        try { arr.block() } catch (_: Exception) { }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    private fun persistFavorites() {
        val obj = JSONObject()
        favorites.forEach { (user, ids) -> obj.put(user, JSONArray(ids)) }
        prefs.edit().putString(KEY_FAVORITES, obj.toString()).apply()
    }

    private fun persistSession() {
        prefs.edit().putString(KEY_SESSION, currentUser?.username).apply()
    }

    // ------------------------------------------------------------------
    // Preloaded test data (requirement 5)
    // ------------------------------------------------------------------

    /**
     * Creates demo users, 13 venues/events around Istanbul and a set of seed
     * reviews so the map is never empty during evaluation.
     */
    private fun seedTestData() {
        val now = System.currentTimeMillis()

        listOf(
            "demo" to "demo123",
            "ayse_k" to "12345",
            "mehmet" to "12345"
        ).forEach { (name, pass) ->
            users.add(User(
                id = UUID.randomUUID().toString(),
                username = name,
                passwordHash = hash(pass),
                createdAt = now - 30L * 24 * 60 * 60 * 1000
            ))
        }

        fun place(
            name: String, desc: String, cat: Category, lat: Double, lng: Double,
            address: String, hours: String, photos: List<String>,
            addedBy: String = "demo", isEvent: Boolean = false,
            eventDate: String? = null, phone: String? = null, website: String? = null
        ): Place = Place(
            id = UUID.randomUUID().toString(),
            name = name,
            description = desc,
            category = cat,
            latitude = lat,
            longitude = lng,
            address = address,
            openingHours = hours,
            photoSources = photos.toMutableList(),
            addedBy = addedBy,
            createdAt = now - (0..60).random() * 24L * 60 * 60 * 1000,
            isEvent = isEvent,
            eventDate = eventDate,
            phone = phone,
            website = website
        )

        val seeded = listOf(
            place(
                "Kahve Dunyasi Karakoy",
                "Cozy specialty coffee roastery with a Bosphorus view. Famous for its Turkish coffee and chocolate brands.",
                Category.CAFE, 41.0255, 28.9744,
                "Kemankes Kaltabi Sk. 2, Karakoy, Beyoglu", "Every day 08:00-23:00",
                listOf("photo_cafe", "photo_restaurant"), phone = "+90 212 000 0001"
            ),
            place(
                "Beyazit State Library",
                "Historic library from 1884 with a stunning reading hall. Quiet and perfect for studying.",
                Category.STUDY, 41.0102, 28.9631,
                "Beyazit Square, Fatih", "Mon-Fri 09:00-19:00, Sat 10:00-16:00",
                listOf("photo_study", "photo_exhibition"), website = "https://beyazitkutuphanesi.gov.tr"
            ),
            place(
                "Salt Galata",
                "Museum, research center and study space inside a former Ottoman bank building.",
                Category.STUDY, 41.0252, 28.9770,
                "Bankalar Cad. 11, Karakoy, Beyoglu", "Tue-Sun 10:00-22:00",
                listOf("photo_exhibition", "photo_study"), website = "https://saltonline.org"
            ),
            place(
                "Cemal Resit Rey Concert Hall",
                "One of Istanbul's main concert venues hosting symphony, jazz and pop performances.",
                Category.CONCERT, 41.0475, 28.9913,
                "Harbiye, Tesvikiye, Sisli", "Box office 10:00-20:00",
                listOf("photo_concert")
            ),
            place(
                "Zorlu Performing Arts Center",
                "Modern stage complex with musicals, opera and international artists.",
                Category.CONCERT, 41.0822, 29.0166,
                "Zorlu Center, Besiktas", "Event days 12:00-23:00",
                listOf("photo_concert", "photo_exhibition")
            ),
            place(
                "Istanbul Modern",
                "Turkey's first museum of modern and contemporary art, right on the Bosphorus shore.",
                Category.EXHIBITION, 41.0205, 28.9742,
                "Kilic Ali Pasa Hamami Sk., Tophane, Beyoglu", "Tue-Sun 10:00-18:00",
                listOf("photo_exhibition"), website = "https://istanbulmodern.org"
            ),
            place(
                "Emirgan Park",
                "One of the largest urban parks of Istanbul, famous for the Tulip Festival in April.",
                Category.PARK, 41.1030, 29.0430,
                "Emirgan, Sariyer", "Open 24 hours",
                listOf("photo_park")
            ),
            place(
                "Gulhane Park",
                "The oldest public park of the city, right next to Topkapi Palace.",
                Category.PARK, 41.0165, 28.9800,
                "Cankurtaran, Fatih", "Open 24 hours",
                listOf("photo_park", "photo_exhibition")
            ),
            place(
                "Ciya Sofrasi",
                "Legendary restaurant serving forgotten Anatolian and Ottoman recipes.",
                Category.RESTAURANT, 40.9900, 29.0270,
                "Guneslibahce Sk. 43, Kadikoy", "Every day 11:30-22:30",
                listOf("photo_restaurant", "photo_cafe"), phone = "+90 216 000 0002"
            ),
            place(
                "Bebek Coffee Corner",
                "Small waterfront cafe popular among students, best sunset in Bebek.",
                Category.CAFE, 41.0783, 29.0442,
                "Cevdetpasa Cad. 108, Bebek, Besiktas", "Every day 07:30-23:30",
                listOf("photo_cafe"), addedBy = "ayse_k"
            ),
            place(
                "Kadikoy Open Air Concert",
                "Summer open-air concert series on the Kadikoy seaside stage. Bring your friends!",
                Category.CONCERT, 40.9880, 29.0260,
                "Kadikoy Coastline, Kadikoy", "Gates open 18:00",
                listOf("photo_concert"), addedBy = "mehmet",
                isEvent = true, eventDate = "20.06.2025 19:00"
            ),
            place(
                "Contemporary Art Biennial",
                "City-wide biennial exhibition featuring 60+ artists from 25 countries.",
                Category.EXHIBITION, 41.0290, 28.9740,
                "Galata Port, Beyoglu", "Tue-Sun 11:00-19:00",
                listOf("photo_exhibition", "photo_study"), addedBy = "ayse_k",
                isEvent = true, eventDate = "05.09.2025 11:00"
            ),
            place(
                "Nisantasi Study Lounge",
                "24/7 silent study lounge with unlimited filter coffee and fast Wi-Fi.",
                Category.STUDY, 41.0480, 28.9930,
                "Tesvikiye Cad. 41, Nisantasi, Sisli", "Open 24 hours",
                listOf("photo_study", "photo_cafe"), addedBy = "mehmet"
            )
        )
        places.addAll(seeded)

        // Seed reviews spread across the places above.
        val seedReviews = listOf(
            Triple(0, "ayse_k", 5 to "Best flat white in Karakoy, the staff is lovely."),
            Triple(0, "mehmet", 4 to "Great view but a bit crowded on weekends."),
            Triple(1, "demo", 5 to "Breathtaking reading hall. Very quiet, ideal for exams."),
            Triple(2, "ayse_k", 4 to "Beautiful architecture, free entry, good Wi-Fi."),
            Triple(3, "demo", 4 to "Fantastic acoustics, book tickets early."),
            Triple(4, "mehmet", 5 to "Saw a great musical here, world class venue."),
            Triple(5, "demo", 5 to "Must-see modern art museum by the Bosphorus."),
            Triple(5, "ayse_k", 4 to "Loved the new collection, cafe is nice too."),
            Triple(6, "mehmet", 5 to "Perfect for a picnic, gorgeous tulips in spring."),
            Triple(7, "ayse_k", 4 to "Peaceful park in the middle of the old city."),
            Triple(8, "demo", 5 to "Authentic Anatolian flavors, the lamb is incredible."),
            Triple(9, "mehmet", 4 to "Charming spot to watch the sunset with a book."),
            Triple(10, "ayse_k", 4 to "Amazing atmosphere by the sea, sound was okay."),
            Triple(12, "demo", 5 to "Saved my finals week, coffee never runs out!")
        )
        seedReviews.forEach { (index, author, data) ->
            if (index < places.size) {
                reviews.add(Review(
                    id = UUID.randomUUID().toString(),
                    placeId = places[index].id,
                    username = author,
                    rating = data.first,
                    comment = data.second,
                    createdAt = now - (1..20).random() * 24L * 60 * 60 * 1000
                ))
            }
        }

        // Give the demo user a few favorites so the Saved screen is not empty.
        favorites["demo"] = hashSetOf(places[0].id, places[5].id, places[8].id, places[12].id)

        persistUsers()
        persistPlaces()
        persistReviews()
        persistFavorites()
    }
}
