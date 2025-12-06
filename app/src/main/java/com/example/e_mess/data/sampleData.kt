package com.example.e_mess.data

data class Post(
    val label: String,
    val images: List<String>
)

object SampleData {

    val posts = listOf(
        Post(
            label = "12/12/2024 Dinner",
            images = listOf(
                "https://picsum.photos/300/200?random=1",
                "https://picsum.photos/300/200?random=2",
                "https://picsum.photos/300/200?random=3"
            )
        ),
        Post(
            label = "12/12/2024 Lunch",
            images = listOf(
                "https://picsum.photos/300/200?random=4",
                "https://picsum.photos/300/200?random=5",
                "https://picsum.photos/300/200?random=6",
                "https://picsum.photos/300/200?random=7"
            )
        ),
        Post(
            label = "13/12/2024 Breakfast",
            images = listOf(
                "https://picsum.photos/300/200?random=8",
                "https://picsum.photos/300/200?random=9",
                "https://picsum.photos/300/200?random=10",
                "https://picsum.photos/300/200?random=11",
                "https://picsum.photos/300/200?random=12"
            )
        ),
        Post(
            label = "13/12/2024 Dinner",
            images = listOf(
                "https://picsum.photos/300/200?random=13",
                "https://picsum.photos/300/200?random=14",
                "https://picsum.photos/300/200?random=15",
                "https://picsum.photos/300/200?random=16",
                "https://picsum.photos/300/200?random=17",
                "https://picsum.photos/300/200?random=18"
            )
        ),
        Post(
            label = "14/12/2024 Lunch",
            images = listOf(
                "https://picsum.photos/300/200?random=19",
                "https://picsum.photos/300/200?random=20",
                "https://picsum.photos/300/200?random=21",
                "https://picsum.photos/300/200?random=22",
                "https://picsum.photos/300/200?random=23",
                "https://picsum.photos/300/200?random=24",
                "https://picsum.photos/300/200?random=25"
            )
        )
    )
}
