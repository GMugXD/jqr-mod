package jqrmod.content.world;

import arc.Core;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.math.geom.*;
import arc.scene.ui.layout.*;
import arc.struct.*;
import arc.util.*;
import arc.util.io.*;
import mindustry.entities.units.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.input.*;
import mindustry.logic.*;
import mindustry.ui.*;
import mindustry.world.*;
import mindustry.world.meta.*;

import static mindustry.Vars.*;

public class FlipSafeBlock extends Block{
	public boolean diagonalSymmetryAxis = false;

	public boolean asymmetrical = false;

	@Nullable
	public Block mirror = null;

	@Override
	public void flipRotation(BuildPlan req, boolean x){
		if (diagonalSymmetryAxis) {
			req.rotation = planRotation(req.rotation ^ ((x ^ invertFlip) ? 3 : 1));
			return;
		}
		if (asymmetrical && mirror != null) {
			req.rotation = planRotation(req.rotation ^ (((x ^ invertFlip ^ ((req.rotation & 1) == 0))) ? 0 : 2));
			req.block = mirror;
			return;
		}
		if (x ^ ((req.rotation & 1) == 1) ^ invertFlip) req.rotation = planRotation(req.rotation ^ 2);
	}

	public FlipSafeBlock(String name){
		super(name);
	}
}
