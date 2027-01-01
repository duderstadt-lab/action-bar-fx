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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;

/**
 * Tests the geometry behind remembering where a bar was left. Pure arithmetic,
 * so it runs headless: no JavaFX toolkit, no screens, no window.
 */
public class WindowPlacementTest {

	/** A laptop: one screen, with room left for the menu bar at the top. */
	private static final Rectangle2D LAPTOP = new Rectangle2D(0, 25, 1440, 875);

	/** A second monitor to the right of it. */
	private static final Rectangle2D EXTERNAL = new Rectangle2D(1440, 0, 2560,
		1440);

	private static final double W = 200, H = 500;

	@Test
	public void leavesAPositionThatIsAlreadyOnScreenAlone() {
		final Point2D p = WindowPlacement.fit(1200, 120, W, H, Collections
			.singletonList(LAPTOP));
		assertEquals(1200, p.getX(), 0.001);
		assertEquals(120, p.getY(), 0.001);
	}

	@Test
	public void keepsASecondMonitorWhileItIsStillPluggedIn() {
		final Point2D p = WindowPlacement.fit(2800, 400, W, H, Arrays.asList(LAPTOP,
			EXTERNAL));
		assertEquals(2800, p.getX(), 0.001);
		assertEquals(400, p.getY(), 0.001);
	}

	/**
	 * The case this is all for: the bar was left on a monitor that is not here
	 * any more, so it would open far off the side of the laptop's screen.
	 */
	@Test
	public void bringsTheBarBackWhenItsScreenIsGone() {
		final Point2D p = WindowPlacement.fit(2800, 400, W, H, Collections
			.singletonList(LAPTOP));
		// Against the right edge of the laptop screen, which is where this user
		// keeps it.
		assertEquals(LAPTOP.getMaxX() - W - 24, p.getX(), 0.001);
		assertEquals(LAPTOP.getMinY() + 24, p.getY(), 0.001);
		assertTrue(onScreen(p, LAPTOP), "the bar has to be reachable");
	}

	@Test
	public void nudgesABarHangingOffTheRightEdgeBackOn() {
		final Point2D p = WindowPlacement.fit(1300, 120, W, H, Collections
			.singletonList(LAPTOP));
		assertEquals(LAPTOP.getMaxX() - W, p.getX(), 0.001);
		assertEquals(120, p.getY(), 0.001);
		assertTrue(onScreen(p, LAPTOP));
	}

	@Test
	public void nudgesABarHangingOffTheBottomBackOn() {
		final Point2D p = WindowPlacement.fit(1200, 800, W, H, Collections
			.singletonList(LAPTOP));
		assertEquals(1200, p.getX(), 0.001);
		assertEquals(LAPTOP.getMaxY() - H, p.getY(), 0.001);
		assertTrue(onScreen(p, LAPTOP));
	}

	/** A bar with many buttons can be taller than the screen; show the top of it. */
	@Test
	public void pinsATallBarToTheTopOfTheScreen() {
		final Point2D p = WindowPlacement.fit(1200, 30, W, 1000, Collections
			.singletonList(LAPTOP));
		assertEquals(LAPTOP.getMinY(), p.getY(), 0.001);
	}

	/** Never under the macOS menu bar, which visual bounds exclude. */
	@Test
	public void staysClearOfTheMenuBar() {
		final Point2D p = WindowPlacement.fit(1200, 0, W, H, Collections
			.singletonList(LAPTOP));
		assertEquals(LAPTOP.getMinY(), p.getY(), 0.001);
	}

	/** A sliver showing is as good as invisible; treat it as a lost screen. */
	@Test
	public void rescuesABarLeftAlmostEntirelyOffTheEdge() {
		final Point2D p = WindowPlacement.fit(1430, 120, W, H, Collections
			.singletonList(LAPTOP));
		assertEquals(LAPTOP.getMaxX() - W - 24, p.getX(), 0.001);
		assertTrue(onScreen(p, LAPTOP));
	}

	/** The desktop's screens arranged to the left of the primary one. */
	@Test
	public void handlesScreensAtNegativeCoordinates() {
		final Rectangle2D left = new Rectangle2D(-1920, 0, 1920, 1080);
		final Point2D p = WindowPlacement.fit(-1900, 200, W, H, Arrays.asList(
			LAPTOP, left));
		assertEquals(-1900, p.getX(), 0.001);
		assertEquals(200, p.getY(), 0.001);
	}

	/**
	 * A bar is placed before it is shown, when its height is still unknown. A
	 * remembered position has to survive that, or every bar would open at the
	 * default spot no matter where it was left.
	 */
	@Test
	public void keepsASavedPositionBeforeTheHeightIsKnown() {
		final Point2D p = WindowPlacement.fit(310, 298, W, 0, Collections
			.singletonList(LAPTOP));
		assertEquals(310, p.getX(), 0.001);
		assertEquals(298, p.getY(), 0.001);
	}

	/** Still rescued from a screen that is gone, height or no height. */
	@Test
	public void rescuesADeadMonitorBeforeTheHeightIsKnown() {
		final Point2D p = WindowPlacement.fit(4200, 900, W, 0, Collections
			.singletonList(LAPTOP));
		assertEquals(LAPTOP.getMaxX() - W - 24, p.getX(), 0.001);
		assertEquals(LAPTOP.getMinY() + 24, p.getY(), 0.001);
	}

	@Test
	public void defaultsToTheRightEdgeOfThePrimaryScreen() {
		final Point2D p = WindowPlacement.defaultPosition(W, H, Arrays.asList(
			LAPTOP, EXTERNAL));
		assertEquals(LAPTOP.getMaxX() - W - 24, p.getX(), 0.001);
		assertEquals(LAPTOP.getMinY() + 24, p.getY(), 0.001);
	}

	/** Nothing to reason about before the toolkit reports any screens. */
	@Test
	public void leavesThePositionAloneWithoutScreens() {
		final Point2D p = WindowPlacement.fit(500, 300, W, H, Collections
			.emptyList());
		assertEquals(500, p.getX(), 0.001);
		assertEquals(300, p.getY(), 0.001);
	}

	/** Every screen in a two-monitor setup, checked from everywhere on it. */
	@Test
	public void alwaysLandsOnSomeScreen() {
		final List<Rectangle2D> screens = Arrays.asList(LAPTOP, EXTERNAL);
		for (double x = -4000; x <= 6000; x += 137) {
			for (double y = -2000; y <= 3000; y += 119) {
				final Point2D p = WindowPlacement.fit(x, y, W, H, screens);
				assertTrue(screens.stream().anyMatch(s -> onScreen(p, s)),
					"left at " + x + "," + y + " landed at " + p);
			}
		}
	}

	/** Is the whole window inside this screen? */
	private static boolean onScreen(final Point2D p, final Rectangle2D screen) {
		return p.getX() >= screen.getMinX() && p.getY() >= screen.getMinY() && p
			.getX() + W <= screen.getMaxX() + 0.001 && p.getY() + H <= screen
				.getMaxY() + 0.001;
	}
}
