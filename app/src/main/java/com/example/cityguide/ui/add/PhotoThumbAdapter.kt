package com.example.cityguide.ui.add

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.example.cityguide.R
import com.example.cityguide.util.ImageStore

/**
 * Horizontal RecyclerView strip showing thumbnails of the photos the user
 * picked on AddPlaceScreen. Tapping a thumbnail removes it from the selection.
 */
class PhotoThumbAdapter(
    private val uris: MutableList<android.net.Uri>,
    private val onClick: (Int) -> Unit
) : RecyclerView.Adapter<PhotoThumbAdapter.Holder>() {

    class Holder(val imageView: ImageView) : RecyclerView.ViewHolder(imageView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val imageView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_photo_thumb, parent, false)
            .findViewById<ImageView>(R.id.imgThumb)
        return Holder(imageView)
    }

    override fun getItemCount(): Int = uris.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        ImageStore.loadInto(holder.imageView.context, uris[position].toString(), holder.imageView)
        holder.imageView.setOnClickListener { onClick(position) }
    }
}
