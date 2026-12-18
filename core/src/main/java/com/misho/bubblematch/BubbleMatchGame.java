package com.misho.bubblematch;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.badlogic.gdx.utils.viewport.Viewport;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

public class BubbleMatchGame extends ApplicationAdapter {
    // Виртуална резолюция на телефон (мащабира се автоматично на всеки екран)
    private static final float WORLD_WIDTH = 480f;
    private static final float WORLD_HEIGHT = 800f;

    private static final int ROWS = 8;
    private static final int COLS = 8;
    private static final float TILE_SIZE = 56f;
    private static final float BOARD_OFFSET_X = (WORLD_WIDTH - COLS * TILE_SIZE) / 2f;
    private static final float BOARD_OFFSET_Y = 120f; // Място отдолу за банер реклама

    private static final float REWARD_BTN_X = 90f;
    private static final float REWARD_BTN_Y = WORLD_HEIGHT / 2f - 55f;
    private static final float REWARD_BTN_W = WORLD_WIDTH - 180f;
    private static final float REWARD_BTN_H = 54f;

    private static final Color[] COLORS = {
        new Color(0.95f, 0.22f, 0.25f, 1f), // Червено
        new Color(0.20f, 0.55f, 0.98f, 1f), // Синьо
        new Color(0.20f, 0.82f, 0.35f, 1f), // Зелено
        new Color(0.98f, 0.65f, 0.15f, 1f), // Оранжево
        new Color(0.80f, 0.28f, 0.90f, 1f)  // Лилаво
    };

    private SpriteBatch batch;
    private Viewport viewport;
    private BitmapFont font;
    private BitmapFont bigFont;
    private GlyphLayout layout;

    private Texture[] bubbleTextures;
    private Texture bombOverlayTexture;
    private Texture selectRingTexture;
    private Texture pixelTexture;

    private Sound sndClick, sndInvalid, sndMatch, sndExplosion, sndLevelUp, sndGameOver;

    private int[][] board = new int[ROWS][COLS];
    private boolean[][] isBomb = new boolean[ROWS][COLS];
    private boolean[][] matched = new boolean[ROWS][COLS];

    private float[][] visualX = new float[ROWS][COLS];
    private float[][] visualY = new float[ROWS][COLS];
    private boolean isAnimating = false;
    private int comboCount = 0;

    private int selectedRow = -1;
    private int selectedCol = -1;

    private float dragStartX = -1, dragStartY = -1;
    private int dragStartRow = -1, dragStartCol = -1;
    private boolean hasSwappedDuringDrag = false;

    private int score = 0;
    private int highScore = 0;
    private int level = 1;
    private int movesLeft = 15;
    private int targetScore = 300;
    private boolean isGameOver = false;

    private Preferences prefs;
    private Vector3 touchPos = new Vector3();

    private AdsController adsController = new AdsController() {
        @Override
        public void showInterstitialAfterLevel() {}

        @Override
        public void showRewardedForExtraMoves(Runnable onRewardEarned) {}
    };

    private int finishedLevelsCount = 0;

    public void setAdsController(AdsController adsController) {
        if (adsController != null) {
            this.adsController = adsController;
        }
    }

    public void onLevelFinished() {
        finishedLevelsCount++;
        if (finishedLevelsCount % 3 == 0) {
            adsController.showInterstitialAfterLevel();
        }
    }

    public void onRewardButtonClicked(Runnable grantExtraMoves) {
        adsController.showRewardedForExtraMoves(grantExtraMoves);
    }

    @Override
    public void create() {
        batch = new SpriteBatch();
        viewport = new ExtendViewport(WORLD_WIDTH, WORLD_HEIGHT);
        viewport.apply(true);

        font = new BitmapFont();
        font.getData().setScale(1.6f);
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);

        bigFont = new BitmapFont();
        bigFont.getData().setScale(2.8f);
        bigFont.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);

        layout = new GlyphLayout();

        prefs = Gdx.app.getPreferences("BubbleMatch3Prefs");
        highScore = prefs.getInteger("highScore", 0);

        createTextures();
        createSounds();
        initBoard();
        setupInput();
    }

    private void createTextures() {
        int texSize = 96;
        bubbleTextures = new Texture[COLORS.length];

        for (int i = 0; i < COLORS.length; i++) {
            Pixmap pm = new Pixmap(texSize, texSize, Pixmap.Format.RGBA8888);
            Color base = COLORS[i];

            // Основен кръг
            pm.setColor(base);
            pm.fillCircle(texSize / 2, texSize / 2, texSize / 2 - 4);

            // Тъмен контур за обем
            pm.setColor(base.r * 0.65f, base.g * 0.65f, base.b * 0.65f, 1f);
            pm.drawCircle(texSize / 2, texSize / 2, texSize / 2 - 4);
            pm.drawCircle(texSize / 2, texSize / 2, texSize / 2 - 5);

            // Бял гланцов отблясък
            pm.setColor(1f, 1f, 1f, 0.45f);
            pm.fillCircle(texSize / 3, texSize / 3, texSize / 6);

            bubbleTextures[i] = new Texture(pm);
            bubbleTextures[i].setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            pm.dispose();
        }

        // Текстура за бомба (златен пръстен и бял кръст)
        Pixmap bombPm = new Pixmap(texSize, texSize, Pixmap.Format.RGBA8888);
        bombPm.setColor(Color.GOLD);
        for (int r = texSize / 2 - 8; r <= texSize / 2 - 4; r++) {
            bombPm.drawCircle(texSize / 2, texSize / 2, r);
        }
        bombPm.setColor(Color.WHITE);
        bombPm.fillRectangle(texSize / 2 - 18, texSize / 2 - 4, 36, 8);
        bombPm.fillRectangle(texSize / 2 - 4, texSize / 2 - 18, 8, 36);
        bombOverlayTexture = new Texture(bombPm);
        bombOverlayTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        bombPm.dispose();

        // Бяла рамка за избрано балонче
        Pixmap selPm = new Pixmap(texSize, texSize, Pixmap.Format.RGBA8888);
        selPm.setColor(Color.WHITE);
        for (int r = texSize / 2 - 4; r <= texSize / 2 - 1; r++) {
            selPm.drawCircle(texSize / 2, texSize / 2, r);
        }
        selectRingTexture = new Texture(selPm);
        selectRingTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        selPm.dispose();

        // Бял пиксел за фонове и панели
        Pixmap pxPm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pxPm.setColor(Color.WHITE);
        pxPm.fill();
        pixelTexture = new Texture(pxPm);
        pxPm.dispose();
    }

    private void setupInput() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                if (pointer > 0) return false;
                touchPos.set(screenX, screenY, 0);
                viewport.unproject(touchPos);

                if (isGameOver) {
                    if (touchPos.x >= REWARD_BTN_X && touchPos.x <= REWARD_BTN_X + REWARD_BTN_W
                            && touchPos.y >= REWARD_BTN_Y && touchPos.y <= REWARD_BTN_Y + REWARD_BTN_H) {
                        onRewardButtonClicked(() -> {
                            movesLeft += 5;
                            isGameOver = false;
                            selectedRow = -1;
                            selectedCol = -1;
                        });
                        return true;
                    }
                    restartGame();
                    return true;
                }
                if (isAnimating) return true;

                int col = (int) ((touchPos.x - BOARD_OFFSET_X) / TILE_SIZE);
                int row = (int) ((touchPos.y - BOARD_OFFSET_Y) / TILE_SIZE);

                if (row >= 0 && row < ROWS && col >= 0 && col < COLS) {
                    dragStartX = touchPos.x;
                    dragStartY = touchPos.y;
                    dragStartRow = row;
                    dragStartCol = col;
                    hasSwappedDuringDrag = false;
                }
                return true;
            }

            @Override
            public boolean touchDragged(int screenX, int screenY, int pointer) {
                if (pointer > 0 || isAnimating || isGameOver || hasSwappedDuringDrag || dragStartRow == -1) return false;
                touchPos.set(screenX, screenY, 0);
                viewport.unproject(touchPos);

                float dx = touchPos.x - dragStartX;
                float dy = touchPos.y - dragStartY;

                if (Math.hypot(dx, dy) > 18f) {
                    int targetRow = dragStartRow;
                    int targetCol = dragStartCol;

                    if (Math.abs(dx) > Math.abs(dy)) {
                        targetCol += (dx > 0) ? 1 : -1;
                    } else {
                        targetRow += (dy > 0) ? 1 : -1;
                    }

                    if (targetRow >= 0 && targetRow < ROWS && targetCol >= 0 && targetCol < COLS) {
                        hasSwappedDuringDrag = true;
                        selectedRow = -1;
                        selectedCol = -1;
                        trySwap(dragStartRow, dragStartCol, targetRow, targetCol);
                    }
                }
                return true;
            }

            @Override
            public boolean touchUp(int screenX, int screenY, int pointer, int button) {
                if (pointer > 0) return false;
                if (!hasSwappedDuringDrag && !isAnimating && !isGameOver && dragStartRow != -1) {
                    handleTileClick(dragStartRow, dragStartCol);
                }
                dragStartRow = -1;
                dragStartCol = -1;
                hasSwappedDuringDrag = false;
                return true;
            }
        });
    }

    private void restartGame() {
        score = 0;
        level = 1;
        movesLeft = 15;
        targetScore = 300;
        isGameOver = false;
        selectedRow = -1;
        selectedCol = -1;
        initBoard();
    }

    private void initBoard() {
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                isBomb[r][c] = false;
                do {
                    board[r][c] = MathUtils.random(COLORS.length - 1);
                } while (hasInitialMatch(r, c));

                visualX[r][c] = BOARD_OFFSET_X + c * TILE_SIZE;
                visualY[r][c] = BOARD_OFFSET_Y + (r + ROWS) * TILE_SIZE;
            }
        }
        isAnimating = true;
    }

    private boolean hasInitialMatch(int r, int c) {
        int color = board[r][c];
        if (c >= 2 && board[r][c - 1] == color && board[r][c - 2] == color) return true;
        if (r >= 2 && board[r - 1][c] == color && board[r - 2][c] == color) return true;
        return false;
    }

    private void handleTileClick(int r, int c) {
        if (selectedRow == -1) {
            selectedRow = r;
            selectedCol = c;
            sndClick.play(0.4f);
        } else {
            boolean isAdjacent = (Math.abs(selectedRow - r) + Math.abs(selectedCol - c)) == 1;
            if (isAdjacent) {
                trySwap(selectedRow, selectedCol, r, c);
            } else {
                sndClick.play(0.4f);
            }
            selectedRow = -1;
            selectedCol = -1;
        }
    }

    private void trySwap(int r1, int c1, int r2, int c2) {
        swap(r1, c1, r2, c2);
        if (findAndClearMatches()) {
            movesLeft--;
            isAnimating = true;
        } else {
            swap(r1, c1, r2, c2);
            sndInvalid.play(0.5f);
        }
    }

    private void swap(int r1, int c1, int r2, int c2) {
        int tempColor = board[r1][c1];
        board[r1][c1] = board[r2][c2];
        board[r2][c2] = tempColor;

        boolean tempBomb = isBomb[r1][c1];
        isBomb[r1][c1] = isBomb[r2][c2];
        isBomb[r2][c2] = tempBomb;

        float tempX = visualX[r1][c1];
        visualX[r1][c1] = visualX[r2][c2];
        visualX[r2][c2] = tempX;

        float tempY = visualY[r1][c1];
        visualY[r1][c1] = visualY[r2][c2];
        visualY[r2][c2] = tempY;
    }

    private void addScore(int points) {
        score += points;
        if (score > highScore) {
            highScore = score;
            prefs.putInteger("highScore", highScore);
            prefs.flush();
        }
    }

    private boolean findAndClearMatches() {
        boolean found = false;
        boolean bombTriggered = false;
        matched = new boolean[ROWS][COLS];
        boolean[][] createBombAt = new boolean[ROWS][COLS];

        for (int r = 0; r < ROWS; r++) {
            int c = 0;
            while (c < COLS) {
                int color = board[r][c];
                int matchLen = 1;
                while (c + matchLen < COLS && board[r][c + matchLen] == color) matchLen++;
                if (matchLen >= 3) {
                    found = true;
                    for (int i = 0; i < matchLen; i++) matched[r][c + i] = true;
                    if (matchLen >= 4) createBombAt[r][c + 1] = true;
                }
                c += matchLen;
            }
        }

        for (int c = 0; c < COLS; c++) {
            int r = 0;
            while (r < ROWS) {
                int color = board[r][c];
                int matchLen = 1;
                while (r + matchLen < ROWS && board[r + matchLen][c] == color) matchLen++;
                if (matchLen >= 3) {
                    found = true;
                    for (int i = 0; i < matchLen; i++) matched[r + i][c] = true;
                    if (matchLen >= 4) createBombAt[r + 1][c] = true;
                }
                r += matchLen;
            }
        }

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (matched[r][c] && isBomb[r][c]) {
                    bombTriggered = true;
                    isBomb[r][c] = false;
                    for (int i = 0; i < COLS; i++) matched[r][i] = true;
                    for (int i = 0; i < ROWS; i++) matched[i][c] = true;
                }
            }
        }

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (createBombAt[r][c]) {
                    matched[r][c] = false;
                    isBomb[r][c] = true;
                    addScore(50);
                }
            }
        }

        if (found) {
            comboCount++;
            if (bombTriggered) {
                sndExplosion.play(0.8f);
            } else {
                sndMatch.play(0.6f, 1.0f + (comboCount - 1) * 0.15f, 0f);
            }
            applyGravity();
        }
        return found;
    }

    private void applyGravity() {
        // В libGDX оста Y сочи НАГОРЕ (ред 0 е най-отдолу)
        for (int c = 0; c < COLS; c++) {
            int emptySpot = 0;
            for (int r = 0; r < ROWS; r++) {
                if (!matched[r][c]) {
                    board[emptySpot][c] = board[r][c];
                    isBomb[emptySpot][c] = isBomb[r][c];
                    visualY[emptySpot][c] = visualY[r][c];
                    emptySpot++;
                } else {
                    addScore(10 * comboCount);
                    isBomb[r][c] = false;
                }
            }
            for (int r = emptySpot; r < ROWS; r++) {
                board[r][c] = MathUtils.random(COLORS.length - 1);
                isBomb[r][c] = false;
                visualY[r][c] = BOARD_OFFSET_Y + (ROWS + (r - emptySpot)) * TILE_SIZE;
            }
        }
    }

    private void updateAnimation(float delta) {
        boolean stillMoving = false;
        float speed = 900f * delta;

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                float targetX = BOARD_OFFSET_X + c * TILE_SIZE;
                float targetY = BOARD_OFFSET_Y + r * TILE_SIZE;

                float dx = targetX - visualX[r][c];
                float dy = targetY - visualY[r][c];

                if (Math.abs(dx) > 1f || Math.abs(dy) > 1f) {
                    stillMoving = true;
                    visualX[r][c] += Math.signum(dx) * Math.min(Math.abs(dx), speed);
                    visualY[r][c] += Math.signum(dy) * Math.min(Math.abs(dy), speed);
                } else {
                    visualX[r][c] = targetX;
                    visualY[r][c] = targetY;
                }
            }
        }

        if (!stillMoving && isAnimating) {
            isAnimating = false;
            if (findAndClearMatches()) {
                isAnimating = true;
            } else {
                comboCount = 0;
                if (score >= targetScore) {
                    level++;
                    movesLeft += 10;
                    targetScore += level * 350;
                    sndLevelUp.play(0.7f);
                    onLevelFinished();
                } else if (movesLeft <= 0) {
                    isGameOver = true;
                    sndGameOver.play(0.7f);
                    onLevelFinished();
                }
            }
        }
    }

    @Override
    public void render() {
        float delta = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        updateAnimation(delta);

        ScreenUtils.clear(0.11f, 0.12f, 0.17f, 1f);
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);

        batch.begin();

        // Тъмен фон зад игралната дъска
        batch.setColor(0.07f, 0.08f, 0.12f, 1f);
        batch.draw(pixelTexture, BOARD_OFFSET_X - 6, BOARD_OFFSET_Y - 6, COLS * TILE_SIZE + 12, ROWS * TILE_SIZE + 12);
        batch.setColor(Color.WHITE);

        // Рисуване на балончетата
        float pad = 3f;
        float drawSize = TILE_SIZE - pad * 2;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                float x = visualX[r][c] + pad;
                float y = visualY[r][c] + pad;

                batch.draw(bubbleTextures[board[r][c]], x, y, drawSize, drawSize);

                if (isBomb[r][c]) {
                    batch.draw(bombOverlayTexture, x, y, drawSize, drawSize);
                }
                if (r == selectedRow && c == selectedCol && !isAnimating) {
                    batch.draw(selectRingTexture, x - 2, y - 2, drawSize + 4, drawSize + 4);
                }
            }
        }

        // Горен панел (крие балончетата докато падат отгоре)
        batch.setColor(0.08f, 0.09f, 0.13f, 1f);
        batch.draw(pixelTexture, 0, BOARD_OFFSET_Y + ROWS * TILE_SIZE + 6, WORLD_WIDTH, WORLD_HEIGHT);
        batch.setColor(Color.WHITE);

        font.setColor(Color.WHITE);
        font.draw(batch, "LEVEL: " + level, 20, WORLD_HEIGHT - 25);
        font.draw(batch, "SCORE: " + score + " / " + targetScore, 20, WORLD_HEIGHT - 60);

        font.setColor(Color.CYAN);
        font.draw(batch, "BEST: " + highScore, 20, WORLD_HEIGHT - 95);

        font.setColor(movesLeft <= 3 ? Color.SALMON : Color.GOLD);
        font.draw(batch, "MOVES: " + movesLeft, WORLD_WIDTH - 155, WORLD_HEIGHT - 55);

        // Зона отдолу за бъдеща AdMob банер реклама
        batch.setColor(0.06f, 0.06f, 0.09f, 1f);
        batch.draw(pixelTexture, 0, 0, WORLD_WIDTH, 80);
        batch.setColor(Color.DARK_GRAY);
        font.draw(batch, "[ AdMob Banner Area ]", 115, 48);
        batch.setColor(Color.WHITE);

        // Екран Game Over
        if (isGameOver) {
            batch.setColor(0f, 0f, 0f, 0.82f);
            batch.draw(pixelTexture, 0, 0, WORLD_WIDTH, WORLD_HEIGHT);
            batch.setColor(Color.WHITE);

            bigFont.setColor(Color.SALMON);
            drawCenteredText(bigFont, "GAME OVER", WORLD_HEIGHT / 2f + 105);

            font.setColor(Color.WHITE);
            drawCenteredText(font, "Level: " + level + "  |  Score: " + score, WORLD_HEIGHT / 2f + 40);

            font.setColor(Color.CYAN);
            drawCenteredText(font, "High Score: " + highScore, WORLD_HEIGHT / 2f + 2);

            // Бутон за реклама с награда (+5 ходове)
            batch.setColor(0.15f, 0.55f, 0.25f, 1f);
            batch.draw(pixelTexture, REWARD_BTN_X, REWARD_BTN_Y, REWARD_BTN_W, REWARD_BTN_H);
            batch.setColor(Color.WHITE);
            drawCenteredText(font, "Ad: +5 Moves", REWARD_BTN_Y + 36f);

            font.setColor(Color.LIGHT_GRAY);
            drawCenteredText(font, "Tap anywhere else to restart", REWARD_BTN_Y - 35f);
        }

        batch.end();
    }

    private void drawCenteredText(BitmapFont f, String text, float y) {
        layout.setText(f, text);
        f.draw(batch, text, (WORLD_WIDTH - layout.width) / 2f, y);
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        batch.dispose();
        font.dispose();
        bigFont.dispose();
        for (Texture t : bubbleTextures) t.dispose();
        bombOverlayTexture.dispose();
        selectRingTexture.dispose();
        pixelTexture.dispose();
        if (sndClick != null) sndClick.dispose();
        if (sndInvalid != null) sndInvalid.dispose();
        if (sndMatch != null) sndMatch.dispose();
        if (sndExplosion != null) sndExplosion.dispose();
        if (sndLevelUp != null) sndLevelUp.dispose();
        if (sndGameOver != null) sndGameOver.dispose();
    }

    private void createSounds() {
        sndClick = generateWavSound(650, 0.04f, false);
        sndInvalid = generateWavSound(180, 0.12f, false);
        sndMatch = generateWavSound(520, 0.14f, false);
        sndExplosion = generateWavSound(95, 0.35f, true);
        sndLevelUp = generateWavSound(780, 0.30f, false);
        sndGameOver = generateWavSound(220, 0.40f, false);
    }

    private Sound generateWavSound(float freq, float durationSec, boolean isNoise) {
        int sampleRate = 22050;
        int numSamples = (int) (sampleRate * durationSec);
        byte[] pcm = new byte[numSamples * 2];
        for (int i = 0; i < numSamples; i++) {
            double fade = 1.0 - ((double) i / numSamples);
            double wave = isNoise ? MathUtils.random(-1f, 1f) : Math.sin(2.0 * Math.PI * i * freq / sampleRate);
            short val = (short) (wave * 32767 * 0.4 * fade);
            pcm[i * 2] = (byte) (val & 0xff);
            pcm[i * 2 + 1] = (byte) (val >> 8 & 0xff);
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            writeString(out, "RIFF");
            writeInt(out, 36 + pcm.length);
            writeString(out, "WAVE");
            writeString(out, "fmt ");
            writeInt(out, 16);
            writeShort(out, (short) 1);
            writeShort(out, (short) 1);
            writeInt(out, sampleRate);
            writeInt(out, sampleRate * 2);
            writeShort(out, (short) 2);
            writeShort(out, (short) 16);
            writeString(out, "data");
            writeInt(out, pcm.length);
            out.write(pcm);

            com.badlogic.gdx.files.FileHandle tempFile = Gdx.files.local("sfx_" + (int)freq + "_" + isNoise + ".wav");
            tempFile.writeBytes(out.toByteArray(), false);
            return Gdx.audio.newSound(tempFile);
        } catch (Exception e) {
            return null;
        }
    }

    private void writeString(ByteArrayOutputStream out, String s) throws IOException {
        out.write(s.getBytes("UTF-8"));
    }

    private void writeInt(ByteArrayOutputStream out, int v) {
        out.write(v & 0xff);
        out.write(v >> 8 & 0xff);
        out.write((v >> 16) & 0xff);
        out.write((v >> 24) & 0xff);
    }

    private void writeShort(ByteArrayOutputStream out, short v) {
        out.write(v & 0xff);
        out.write(v >> 8 & 0xff);
    }
}
