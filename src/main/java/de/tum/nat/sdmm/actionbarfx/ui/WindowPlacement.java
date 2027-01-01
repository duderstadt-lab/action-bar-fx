/*-
 * #%L
 * JavaFX action bars for Fiji. Vertical bars of colored buttons that launch ImageJ commands and scripts.
 * %%
 * Copyright (C) 2026 - 2027 Karl Duderstadt
 * %%
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 * 
 * 1. Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 * 
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 * #L%
 */
package de.tum.nat.sdmm.actionbarfx.ui;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.scijava.prefs.PrefService;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;
import javafx.stage.Stage;

/**
 * Remembers where each bar was left, and puts it back there — but only somewhere
 * it can actually be seen.
 * <p>
 * The position is a per-machine preference rather than part of {@code bar.json}:
 * a bar folder is made to be zipped and shared, and one person's screen
 * coordinates have no business travelling with it.
 * <p>
 * A remembered position is never trusted blindly. Carry a session from a desktop
 * with a second monitor to a laptop and the saved spot can be somewhere no
 * screen reaches, which would open the bar invisibly off the edge of the
 * desktop. Every position is checked against the screens that exist right now.
 */
public final class WindowPlacement {

	/** Gap from the screen edge for a bar with nowhere remembered to go. */
	private static final double MARGIN = 24;

	/**
	 * How much of the window has to fall on a screen for that screen to count as
	 * the one it was left on. Below this the saved spot is treated as belonging
	 * to a screen that is no longer here.
	 */
	private static final double MIN_VISIBLE_WIDTH = 120;
	private static final double MIN_VISIBLE_HEIGHT = 60;

	private WindowPlacement() {}

	/**
	 * Positions a bar before it is shown: where it was left, or against the right
	 * edge of the primary screen the first time.
	 * <p>
	 * The height is not known until the window is on screen, so this is a first
	 * approximation; {@link #ensureVisible} settles it.
	 */
	public static void restore(final Stage stage, final File barDir,
		final PrefService prefs)
	{
		final List<Rectangle2D> screens = screens();
		final Point2D saved = read(barDir, prefs);
		// Height 0: only the top of the window can be placed sensibly until the
		// content has been laid out, but this already rules out a dead monitor.
		final Point2D start = saved != null ? fit(saved.getX(), saved.getY(), stage
			.getWidth(), 0, screens) : defaultPosition(stage.getWidth(), 0, screens);
		stage.setX(start.getX());
		stage.setY(start.getY());
	}

	/**
	 * Moves the window onto a screen if its position does not land on one. Called
	 * once the window is up, when its real size is known.
	 */
	public static void ensureVisible(final Stage stage) {
		final Point2D fitted = fit(stage.getX(), stage.getY(), stage.getWidth(),
			stage.getHeight(), screens());
		stage.setX(fitted.getX());
		stage.setY(fitted.getY());
	}

	/** Stores where a bar is now, to be restored next time it is opened. */
	public static void remember(final Stage stage, final File barDir,
		final PrefService prefs)
	{
		if (prefs == null || stage.isIconified()) return;
		final double x = stage.getX(), y = stage.getY();
		if (!Double.isFinite(x) || !Double.isFinite(y)) return;
		prefs.put(WindowPlacement.class, key(barDir), x + "," + y);
	}

	/**
	 * The position to open a window of this size at, given the screens that
	 * exist: the saved one when it still lands on a screen, nudged so the whole
	 * window fits, and the default position when it does not.
	 * <p>
	 * Pure geometry, so the awkward cases can be tested without a display.
	 */
	public static Point2D fit(final double x, final double y, final double width,
		final double height, final List<Rectangle2D> screens)
	{
		if (screens == null || screens.isEmpty()) return new Point2D(x, y);

		Rectangle2D best = null;
		// Not 0: the window has no height yet when a bar is placed before it is
		// shown, and a zero-area overlap still identifies the right screen.
		double bestArea = -1;
		for (final Rectangle2D screen : screens) {
			final double overlapW = Math.min(x + width, screen.getMaxX()) - Math.max(
				x, screen.getMinX());
			final double overlapH = Math.min(y + height, screen.getMaxY()) - Math.max(
				y, screen.getMinY());
			if (overlapW < Math.min(MIN_VISIBLE_WIDTH, width)) continue;
			if (overlapH < Math.min(MIN_VISIBLE_HEIGHT, height)) continue;
			final double area = overlapW * overlapH;
			if (area > bestArea) {
				bestArea = area;
				best = screen;
			}
		}

		if (best == null) return defaultPosition(width, height, screens);
		return clamp(x, y, width, height, best);
	}

	/** Against the right edge of the primary screen, near the top. */
	public static Point2D defaultPosition(final double width, final double height,
		final List<Rectangle2D> screens)
	{
		final Rectangle2D screen = screens == null || screens.isEmpty()
			? new Rectangle2D(0, 0, 1280, 800) : screens.get(0);
		return clamp(screen.getMaxX() - width - MARGIN, screen.getMinY() + MARGIN,
			width, height, screen);
	}

	/** The visible area of each screen, the primary one first. */
	public static List<Rectangle2D> screens() {
		final List<Rectangle2D> bounds = new ArrayList<>();
		// Visual bounds, so a bar is never placed under the menu bar or the dock.
		bounds.add(Screen.getPrimary().getVisualBounds());
		for (final Screen screen : Screen.getScreens()) {
			final Rectangle2D visual = screen.getVisualBounds();
			if (!bounds.contains(visual)) bounds.add(visual);
		}
		return bounds;
	}

	/** Holds a window inside one screen, pinned to the top left if it is bigger. */
	private static Point2D clamp(final double x, final double y,
		final double width, final double height, final Rectangle2D screen)
	{
		final double maxX = Math.max(screen.getMinX(), screen.getMaxX() - width);
		final double maxY = Math.max(screen.getMinY(), screen.getMaxY() - height);
		return new Point2D(Math.min(Math.max(x, screen.getMinX()), maxX), Math.min(
			Math.max(y, screen.getMinY()), maxY));
	}

	private static Point2D read(final File barDir, final PrefService prefs) {
		if (prefs == null) return null;
		final String value = prefs.get(WindowPlacement.class, key(barDir), "");
		if (value == null || value.isEmpty()) return null;
		final String[] parts = value.split(",");
		if (parts.length != 2) return null;
		try {
			final double x = Double.parseDouble(parts[0].trim());
			final double y = Double.parseDouble(parts[1].trim());
			if (!Double.isFinite(x) || !Double.isFinite(y)) return null;
			return new Point2D(x, y);
		}
		catch (final NumberFormatException e) {
			return null;
		}
	}

	/**
	 * A preference key for one bar folder. Java preference keys are capped at 80
	 * characters, which a full path can exceed, so this is the folder's name with
	 * a hash of its path to keep two bars of the same name apart.
	 */
	private static String key(final File barDir) {
		String path;
		try {
			path = barDir.getCanonicalPath();
		}
		catch (final IOException e) {
			path = barDir.getAbsolutePath();
		}
		final String name = barDir.getName();
		return "pos." + name.substring(0, Math.min(32, name.length())) + "." +
			Integer.toHexString(path.hashCode());
	}
}
