package jqrmod.content.world;

import arc.*;
import arc.Graphics.*;
import arc.Graphics.Cursor.*;
import arc.Input.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.geom.*;
import arc.scene.ui.*;
import arc.scene.ui.layout.*;
import arc.struct.*;
import arc.util.*;
import arc.util.io.*;
import arc.util.pooling.*;
import mindustry.core.*;
import mindustry.gen.*;
import mindustry.logic.*;
import mindustry.mod.*;
import mindustry.ui.*;
import mindustry.ui.dialogs.*;
import mindustry.world.*;
import mindustry.world.meta.*;

import java.nio.*;
import java.nio.charset.*;
import java.util.*;

import static mindustry.Vars.*;

public class PageMessageBlock extends Block{

	@NoPatch
	public int maxTextLength = 400;
	public int maxNewlines = 24;

	public static final int removePage = -1;
	public static final int insertPage = -2;
	public static final int appendPage = -3;

	public PageMessageBlock(String name){
		super(name);
		configurable = true;
		solid = true;
		destructible = true;
		group = BlockGroup.logic;
		drawDisabled = false;
		envEnabled = Env.any;

		config(byte[].class, (PageMessageBuild tile, byte[] data) -> {
			if(!accessible()) return; //no.
			tile.fromBytes(data);
			//tile.validate();
		});

		config(String.class, (PageMessageBuild tile, String text) -> {
			if(text.length() > maxTextLength || !accessible()){
				return; //no.
			}

			var page = tile.getCurrentPage();
			page.ensureCapacity(text.length());
			page.setLength(0);

			text = text.trim();
			int count = 0;
			for(int i = 0; i < text.length(); i++){
				char c = text.charAt(i);
				if(c == '\n'){
					if(count++ <= maxNewlines){
						page.append('\n');
					}
				}else{
					page.append(c);
				}
			}
		});

		config(Integer.class, (PageMessageBuild tile, Integer indexb) -> {
			if(!accessible()) return; //no.
			int index = indexb;
			if(index < 0) {
				switch(index){
					case removePage:
						if(tile.pages.size <= 1) break;
						tile.pages.remove(tile.pageIndex);
						if(tile.pageIndex == tile.pages.size) --tile.pageIndex;
						break;
					case insertPage:
						tile.pages.insert(tile.pageIndex, (StringBuilder)null);
						break;
					case appendPage:
						tile.pageIndex = tile.pages.size;
						tile.pages.add((StringBuilder)null);
						break;
				}
			}
			else if(index >= tile.pages.size) tile.pageIndex = tile.pages.size - 1;
			else tile.pageIndex = index;
		});
	}

	public boolean accessible(){
		return !privileged || state.rules.editor || state.rules.allowEditWorldProcessors;
	}

	@Override
	public boolean canBreak(Tile tile){
		return accessible();
	}

	public class PageMessageBuild extends Building implements LReadable, LWritable, LPrintable{
		public Seq<StringBuilder> pages = new Seq(true){{
			this.add((StringBuilder)null);
		}};
		int pageIndex = 0;

		@Override
		public void drawSelect(){
			if(renderer.pixelate) return;

			Font font = Fonts.outline;
			GlyphLayout l = Pools.obtain(GlyphLayout.class, GlyphLayout::new);
			boolean ints = font.usesIntegerPositions();
			font.getData().setScale(1 / 4f / Scl.scl(1f));
			font.setUseIntegerPositions(false);

			String message = getCurrentPageText();
			String text = message.isEmpty() ? "[lightgray]" + Core.bundle.get("empty") : UI.formatIcons(message);

			l.setText(font, text, Color.white, 90f, Align.left, true);
			float offset = 1f;
			float gap = 6f;

			Draw.color(0f, 0f, 0f, 0.2f);
			Fill.rect(x, y - tilesize/2f - l.height/2f - offset - gap, l.width + offset*2f, l.height + offset*2f);
			Draw.color();
			font.setColor(message.length() == 0 ? Color.lightGray : Color.white);
			font.draw(text, x - l.width/2f, y - tilesize/2f - offset - gap, 90f, Align.left, true);
			font.setColor(Color.white);
			font.draw((pageIndex + 1) + "/" + pages.size, x, y - tilesize/2f - offset, 0f, Align.center, true);
			font.setUseIntegerPositions(ints);

			font.getData().setScale(1f);

			Pools.free(l);
		}

		@Override
		public boolean shouldShowConfigure(Player player){
			return accessible();
		}

		public StringBuilder getPage(int i){
			var page = pages.get(i);
			if(page == null){
				page = new StringBuilder();
				pages.set(i, page);
			}
			return page;
		}

		public StringBuilder getCurrentPage(){
			return getPage(pageIndex);
		}

		public String getPageText(int i){
			var page = pages.get(i);
			if(page == null) return "";
			return page.toString();
		}

		public String getCurrentPageText(){
			return getPageText(pageIndex);
		}

		@Override
		public void buildConfiguration(Table table){
			table.button(Icon.cancel, Styles.cleari, () -> {
				configure(removePage);
			}).size(40f);
			table.button(Icon.left, Styles.cleari, () -> {
				if(pageIndex > 0) configure(pageIndex - 1);
			}).size(40f);
			table.button(Icon.pencil, Styles.cleari, () -> {
				if(mobile){
					var contents = getCurrentPageText();
					Core.input.getTextInput(new TextInput(){{
						text = contents;
						multiline = true;
						maxLength = maxTextLength;
						accepted = str -> {
							if(!str.equals(contents)) configure(str);
						};
					}});
				}else{
					BaseDialog dialog = new BaseDialog("@editmessage");
					dialog.setFillParent(false);
					TextArea a = dialog.cont.add(new TextArea(getCurrentPageText().replace("\r", "\n"))).size(380f, 160f).get();
					a.setFilter((textField, c) -> {
						if(c == '\n'){
							int count = 0;
							for(int i = 0; i < textField.getText().length(); i++){
								if(textField.getText().charAt(i) == '\n'){
									count++;
								}
							}
							return count < maxNewlines;
						}
						return true;
					});
					a.setMaxLength(maxTextLength);
					dialog.cont.row();
					dialog.cont.label(() -> a.getText().length() + " / " + maxTextLength).color(Color.lightGray);
					dialog.buttons.button("@ok", () -> {
						if(!a.getText().equals(getCurrentPageText())) configure(a.getText());
						dialog.hide();
					}).size(130f, 60f);
					dialog.update(() -> {
						if(tile.build != this){
							dialog.hide();
						}
					});
					dialog.closeOnBack();
					dialog.show();
				}
				deselect();
			}).size(40f);
			table.button(Icon.right, Styles.cleari, () -> {
				if(pageIndex < pages.size - 1) configure(pageIndex + 1);
				else configure(appendPage);
			}).size(40f);
			table.button(Icon.add, Styles.cleari, () -> {
				configure(insertPage);
			}).size(40f);
		}

		@Override
		public boolean onConfigureBuildTapped(Building other){
			if(this == other || !accessible()){
				deselect();
				return false;
			}

			return true;
		}

		@Override
		public Cursor getCursor(){
			return !accessible() ? SystemCursor.arrow : super.getCursor();
		}

		@Override
		public boolean readable(LExecutor exec){
			return isValid();
		}

		@Override
		public void read(LVar position, LVar output){
			int address = position.numi();
			var page = getCurrentPage();
			output.setnum(address < 0 || address >= page.length() ? (address == -1 ? pageIndex : pages.size) : page.charAt(address));
		}

		@Override
		public boolean writable(LExecutor exec){
			return isValid();
		}

		@Override
		public void write(LVar position, LVar value){
			int index = position.numi();
			if(index < 0) return;
			configure(index);
			int command = value.numi();
			switch(-command){
				case removePage:
				case insertPage:
				case appendPage:
					configure(-command);
				case 0:
				default:
					break;
			}
		}

		@Override
		public boolean printable(LExecutor exec) {
			return isValid() && (exec.privileged || (team == exec.team && !privileged));
		}

		@Override
		public void print(StringBuilder text) {
			var page = getCurrentPage();
			page.setLength(0);
			page.append(text, 0, Math.min(text.length(), maxTextLength));
		}

		@Override
		public double sense(LAccess sensor){
			return switch(sensor){
				case bufferSize -> getCurrentPage().length();
				default -> super.sense(sensor);
			};
		}

		@Override
		public void damage(float damage){
			if(privileged) return;
			super.damage(damage);
		}

		@Override
		public boolean canPickup(){
			return false;
		}

		@Override
		public boolean collide(Bullet other){
			return !privileged;
		}

		@Override
		public void handleString(Object value){
			var page = getCurrentPage();
			page.setLength(0);
			page.append(value);
		}

		@Override
		public void updateTableAlign(Table table){
			Vec2 pos = Core.input.mouseScreen(x, y + size * tilesize / 2f + 1);
			table.setPosition(pos.x - Core.scene.marginLeft, pos.y - Core.scene.marginBottom, Align.bottom);
		}

		public byte[] toBytes(){
			var bb = ByteBuffer.allocate(pages.size * 1204 + 8);
			bb.putInt(pageIndex);
			int count = pages.size;
			bb.putInt(count);
			for(int i = 0; i < count; ++i){
				String p = getPageText(i);
				byte[] bytes = p.getBytes(StandardCharsets.UTF_8);
				bb.putInt(bytes.length);
				bb.put(bytes);
			}
			return Arrays.copyOfRange(bb.array(), bb.arrayOffset(), bb.position());
			
		}

		public void fromBytes(byte[] bs){
			var bb = ByteBuffer.wrap(bs);
			pageIndex = bb.getInt();
			int count = bb.getInt();
			if(count < 1) count = 1;
			pages.setSize(count);
			for(int i = 0; i < count; ++i){
				var ar = new byte[bb.getInt()];
				bb.get(ar);
				pages.set(i, new StringBuilder(new String(ar, StandardCharsets.UTF_8)));
			}
			
		}

		public void validate(){
			for(int p = 0; p < pages.size; ++p){
				var page = getPage(p);
				if(page.length() > maxTextLength){
					page.setLength(0);
					continue; //no.
				}

				String text = page.toString();
				page.ensureCapacity(text.length());
				page.setLength(0);

				text = text.trim();
				int count = 0;
				for(int i = 0; i < text.length(); i++){
					char c = text.charAt(i);
					if(c == '\n'){
						if(count++ <= maxNewlines){
							page.append('\n');
						}
					}else{
						page.append(c);
					}
				}
			}
		}

		@Override
		public byte[] config(){
			return toBytes();
		}

		@Override
		public void write(Writes write){
			super.write(write);
			write.i(pageIndex);
			int count = pages.size;
			write.i(count);
			for(int i = 0; i < count; ++i){
				write.str(getPageText(i));
			}
		}

		@Override
		public void read(Reads read, byte revision){
			super.read(read, revision);
			pageIndex = read.i();
			int count = read.i();
			if(count < 1) count = 1;
			pages.setSize(count);
			for(int i = 0; i < count; ++i){
				pages.set(i, new StringBuilder(read.str()));
			}
		}
	}
}

