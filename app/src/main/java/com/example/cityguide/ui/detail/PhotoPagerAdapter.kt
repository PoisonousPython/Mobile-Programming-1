package com.example.cityguide.ui.detail

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.example.cityguide.R
import com.example.cityguide.util.ImageStore

/**
 * RecyclerView adapter powering the ViewPager2 photo gallery at the top of
 * PlaceDetailActivity. ViewPager2 is built on RecyclerView, which also
 * satisfies the "must use a RecyclerView" requirement.
 */
class PhotoPagerAdapter(
    private val context: Context,
    private val photoSources: List<String>
) : RecyclerView.Adapter<PhotoPagerAdapter.PhotoHolder>() {

    class PhotoHolder(val imageView: ImageView) : RecyclerView.ViewHolder(imageView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PhotoHolder {
        val imageView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_photo, parent, false)
            .findViewById<ImageView>(R.id.imgPhoto)
        return PhotoHolder(imageView)
    }

    override fun getItemCount(): Int = photoSources.size

    override fun onBindViewHolder(holder: PhotoHolder, position: Int) {
        // Resolves file URIs, content URIs and bundled drawable names.
        ImageStore.loadInto(context, photoSources[position], holder.imageView)
    }
}
