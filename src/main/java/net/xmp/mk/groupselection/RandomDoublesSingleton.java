package net.xmp.mk.groupselection;

import java.util.Iterator;
import java.util.Random;

public class RandomDoublesSingleton {

	private static final class RandomBackedRandomDoubles implements RandomDoubles {

		private final Random random = new Random();

		@Override
		public double next() {
			return random.nextDouble();
		}

	}

	private static final class ZeroRandomDoubles implements RandomDoubles {

		@Override
		public double next() {
			return 0;
		}

	}

	private static final class ListBackedRandomDoubles implements RandomDoubles {

		private final Iterator<Double> numbersToReturn;

		private ListBackedRandomDoubles(Iterable<Double> numbersToReturn) {
			this.numbersToReturn = numbersToReturn.iterator();
		}

		@Override
		public double next() {
			return numbersToReturn.next();
		}

	}

	private static RandomDoubles INSTANCE = new RandomBackedRandomDoubles();

	public static RandomDoubles instance() {
		return INSTANCE;
	}

	public static void returnZeroes() {
		INSTANCE = new ZeroRandomDoubles();
	}

	public static void returnElementsFromList(Iterable<Double> numbersToReturn) {
		INSTANCE = new ListBackedRandomDoubles(numbersToReturn);
	}

}
