package com.example.cityguide.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Categories a place/event can belong to.
 *
 * [markerHue] is the HSL hue (0-360) used by Google Maps'
 * [com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker]
 * so every category gets its own pin color on the Explore map:
 *   Cafe = orange, Study = blue, Concert = purple, Exhibition = yellow,
 *   Restaurant = red, Park = green.
 */
enum class Category(val displayName: String, val markerHue: Float) {
    CAFE("Cafe", 30f),
    STUDY("Study Space", 210f),
    CONCERT("Concert", 275f),
    EXHIBITION("Exhibition", 55f),
    RESTAURANT("Restaurant", 0f),
    PARK("Park", 120f);

    companion object {
        /** Safe enum lookup used when deserializing from JSON. */
        fun from(name: String): Category =
            values().firstOrNull { it.name == name } ?: CAFE
    }
}

/**
 * A registered user of the app. Passwords are never stored in plain text,
 * only their SHA-256 hash (see [DataRepository.hash]).
 */
data class User(
    val id: String,
    val username: String,
    val passwordHash: String,
    val createdAt: Long
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("username", username)
        put("passwordHash", passwordHash)
        put("createdAt", createdAt)
    }

    companion object {
        fun fromJson(o: JSONObject): User = User(
            id = o.getString("id"),
            username = o.getString("username"),
            passwordHash = o.getString("passwordHash"),
            createdAt = o.optLong("createdAt", 0L)
        )
    }
}

/**
 * A point of interest shown on the map. Can be a permanent venue (cafe,
 * library...) or a one-time event (concert, exhibition) when [isEvent] is true.
 *
 * [photoSources] contains photo identifiers. Seeded places reference bundled
 * drawable names ("photo_cafe", ...); user-added places reference local file
 * URIs created by com.example.cityguide.util.ImageStore.
 */
data class Place(
    val id: String,
    val name: String,
    val description: String,
    val category: Category,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val openingHours: String,
    val photoSources: MutableList<String>,
    val addedBy: String,
    val createdAt: Long,
    val isEvent: Boolean = false,
    val eventDate: String? = null,
    val phone: String? = null,
    val website: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("description", description)
        put("category", category.name)
        put("lat", latitude)
        put("lng", longitude)
        put("address", address)
        put("hours", openingHours)
        put("photos", JSONArray(photoSources))
        put("addedBy", addedBy)
        put("createdAt", createdAt)
        put("isEvent", isEvent)
        put("eventDate", eventDate ?: "")
        put("phone", phone ?: "")
        put("website", website ?: "")
    }

    companion object {
        fun fromJson(o: JSONObject): Place {
            val photos = mutableListOf<String>()
            val arr = o.optJSONArray("photos")
            if (arr != null) {
                for (i in 0 until arr.length()) photos.add(arr.getString(i))
            }
            return Place(
                id = o.getString("id"),
                name = o.getString("name"),
                description = o.optString("description", ""),
                category = Category.from(o.optString("category", "CAFE")),
                latitude = o.getDouble("lat"),
                longitude = o.getDouble("lng"),
                address = o.optString("address", ""),
                openingHours = o.optString("hours", ""),
                photoSources = photos,
                addedBy = o.optString("addedBy", "system"),
                createdAt = o.optLong("createdAt", 0L),
                isEvent = o.optBoolean("isEvent", false),
                eventDate = o.optString("eventDate", "").ifEmpty { null },
                phone = o.optString("phone", "").ifEmpty { null },
                website = o.optString("website", "").ifEmpty { null }
            )
        }
    }
}

/**
 * A user review with a 1-5 star rating. Mutable fields allow a user to edit
 * their existing review (the repository "upserts" instead of duplicating).
 */
data class Review(
    val id: String,
    val placeId: String,
    val username: String,
    var rating: Int,
    var comment: String,
    var createdAt: Long
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("placeId", placeId)
        put("username", username)
        put("rating", rating)
        put("comment", comment)
        put("createdAt", createdAt)
    }

    companion object {
        fun fromJson(o: JSONObject): Review = Review(
            id = o.getString("id"),
            placeId = o.getString("placeId"),
            username = o.getString("username"),
            rating = o.optInt("rating", 5),
            comment = o.optString("comment", ""),
            createdAt = o.optLong("createdAt", 0L)
        )
    }
}
