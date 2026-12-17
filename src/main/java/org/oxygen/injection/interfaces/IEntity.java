package org.oxygen.injection.interfaces;

import net.minecraft.util.AxisAlignedBB;

public interface IEntity {
	int oxygen$getNextStepDistance();

	void oxygen$setNextStepDistance(int i);

	int oxygen$getFire();

	void oxygen$setFire(final int p0);

	boolean oxygen$getInWeb();

	void oxygen$setInWeb(boolean inWeb);

	AxisAlignedBB oxygen$getBoundingBox();
}
