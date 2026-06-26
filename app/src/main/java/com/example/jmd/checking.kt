package com.example.jmd

class MusicPlayer {
    fun playSong() {
        println("Song Playing")
    }


}

class Phone {

    private val player = MusicPlayer()

    fun playSong() {
        player.playSong()
    }
}



fun main(){


}