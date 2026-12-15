package com.leaderboard.backend;

import jakarta.persistence.*;

/** A Pro board's logo (PNG, at most 256px), kept apart from the board row so it isn't loaded with it. */
@Entity
@Table(name = "board_logos")
public class BoardLogo {

    @Id
    @Column(name = "board_name", length = 100)
    private String boardName;

    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] data;

    public String getBoardName() {
        return boardName;
    }

    public void setBoardName(String boardName) {
        this.boardName = boardName;
    }

    public byte[] getData() {
        return data;
    }

    public void setData(byte[] data) {
        this.data = data;
    }
}
