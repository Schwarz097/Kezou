package com.example.kezou.desktop;

import com.example.kezou.calculation.Casting;
import com.example.kezou.direction.Projection;
import com.example.kezou.model.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;

public class DesktopTest {

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static City city(int id,String name,double latitude,double longitude) {
        return new City(id,name,"CA","ON",latitude,longitude,1);
    }

    private static void headingTest() {
        check(Desktop.parseHeading("0")==0,"North");
        check(Desktop.parseHeading("360")==0,"360 wraps to north");
        check(Desktop.parseHeading("135.5")==135.5,"Decimal heading");
        for (String invalid : new String[]{"","-1","361","NaN","Infinity","north"}) {
            try {
                Desktop.parseHeading(invalid);
                throw new AssertionError("Accepted: "+invalid);
            } catch (IllegalArgumentException expected) {
            }
        }

        City origin = city(1,"Origin",34.62,112.45);
        City north = city(2,"North",35.62,112.45);
        check(Desktop.direction(origin,north,0)==AcquiredTrigram.LI,"Facing target should be Li");
        check(Desktop.direction(origin,north,180)==AcquiredTrigram.KAN,"Behind should be Kan");
        check(Desktop.direction(origin,north,90)==AcquiredTrigram.ZHEN,"Left should be Zhen");
        check(Desktop.direction(origin,north,270)==AcquiredTrigram.DUI,"Right should be Dui");
        try {
            Desktop.direction(origin,origin,0);
            throw new AssertionError("Identical coordinates");
        } catch (IllegalArgumentException expected) {
        }

        double azimuth=Projection.getAzimuth(43.65333,-79.38389,23.11667,113.25);
        check(azimuth>260 && azimuth<263,"Toronto to Guangzhou projected azimuth");
    }

    private static void textTest() throws Exception {
        HexTextLookup lookup=new HexTextLookup();
        Set<Integer> numbers=new HashSet<>();

        for(CongenitalTrigram upper:CongenitalTrigram.values()) {
            for(CongenitalTrigram lower:CongenitalTrigram.values()) {
                Hex hex=new Hex(upper,lower);
                numbers.add(hex.getOrder());
                for(boolean english:new boolean[]{false,true}) {
                    check(!lookup.getName(hex,english).isBlank(),"Hex name");
                    check(!lookup.getJudgment(hex,english).isBlank(),"Judgment");
                    for(int i=1;i<=6;i++) check(!lookup.getLine(hex,i,english).isBlank(),"Line "+i);
                }
            }
        }

        check(numbers.size()==64,"King Wen order");
        Divination time=Casting.congenitalCasting(2026,12,25,21);
        check(time.getOriginal().getUpper()==CongenitalTrigram.ZHEN,"Time upper");
        check(time.getOriginal().getLower()==CongenitalTrigram.KUN,"Time lower");
        check(time.getMovingLine()==2,"Moving line");
        check(lookup.getName(time.getOriginal(),false).equals("雷地豫"),"Time text");
        check(time.getChanged().getLine(2)!=time.getOriginal().getLine(2),"Changed line");
    }

    private static void compassTest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            CompassView view=new CompassView();
            view.setFont(new Font("Dialog",Font.PLAIN,15));
            view.setSize(460,460);
            check(view.getUpperTrigram()==CongenitalTrigram.QIAN,"Initial upper");
            check(view.getLowerTrigram()==AcquiredTrigram.LI,"Initial lower");
            view.setLowerTrigram(AcquiredTrigram.KAN);
            check(view.getLowerTrigram()==AcquiredTrigram.KAN,"Programmatic selection");
            view.setLowerLocked(true);
            MouseWheelEvent middle=new MouseWheelEvent(view,MouseEvent.MOUSE_WHEEL,0,0,
                    230,110,0,false,MouseWheelEvent.WHEEL_UNIT_SCROLL,1,1);
            view.dispatchEvent(middle);
            check(view.getLowerTrigram()==AcquiredTrigram.KAN,"Locked middle ring");
            view.setLowerLocked(false);
            view.dispatchEvent(middle);
            check(view.getLowerTrigram()==AcquiredTrigram.QIAN,"Unlocked middle wheel");
            MouseWheelEvent outer=new MouseWheelEvent(view,MouseEvent.MOUSE_WHEEL,0,0,
                    230,45,0,false,MouseWheelEvent.WHEEL_UNIT_SCROLL,1,1);
            view.dispatchEvent(outer);
            check(view.getUpperTrigram()==CongenitalTrigram.KUN,"Outer wheel");

            CompassView drag=new CompassView();
            drag.setFont(new Font("Dialog",Font.PLAIN,15));
            drag.setSize(460,460);
            drag.dispatchEvent(new MouseEvent(drag,MouseEvent.MOUSE_PRESSED,1,0,230,45,1,false,MouseEvent.BUTTON1));
            drag.dispatchEvent(new MouseEvent(drag,MouseEvent.MOUSE_DRAGGED,2,MouseEvent.BUTTON1_DOWN_MASK,415,230,0,false,MouseEvent.BUTTON1));
            drag.dispatchEvent(new MouseEvent(drag,MouseEvent.MOUSE_RELEASED,3,0,415,230,1,false,MouseEvent.BUTTON1));
            check(drag.getUpperTrigram()==CongenitalTrigram.GEN,"Drag snap");
            BufferedImage image=new BufferedImage(460,460,BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics=image.createGraphics();
            view.paint(graphics);
            graphics.dispose();
            check(image.getRGB(230,230)!=0,"Compass render");
            view.removeNotify();
            drag.removeNotify();
        });
    }

    private static void layout(Component component) {
        if (component instanceof Container container) {
            container.doLayout();
            for(Component child : container.getComponents()) layout(child);
        }
    }

    private static BufferedImage render(JComponent component,int width,int height) {
        component.setSize(width,height);
        layout(component);
        BufferedImage image=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics=image.createGraphics();
        component.printAll(graphics);
        graphics.dispose();
        return image;
    }

    private static void uiTest() throws Exception {
        HexTextLookup lookup=new HexTextLookup();
        Divination divination=Casting.congenitalCasting(2026,12,26,23);
        SwingUtilities.invokeAndWait(() -> {
            Desktop.ModeButton mode=new Desktop.ModeButton("近在眼前",true);
            check(render(mode,200,40).getRGB(6,6)==0xff512a23,"Selected redwood");
            mode.setSelected(false);
            check(render(mode,200,40).getRGB(6,6)==0xffcdb99a,"Unselected paper");
            mode.setSelected(true);
            check(render(mode,200,40).getRGB(6,6)==0xff512a23,"Selected again");

            for(boolean english : new boolean[]{false,true}) {
                JPanel diagrams=Desktop.resultDiagrams(divination,lookup,english);
                for(int width : new int[]{850,1556,850,1024}) {
                    int height=diagrams.getPreferredSize().height;
                    BufferedImage image=render(diagrams,width,height);
                    check(diagrams.getComponentCount()==3,"Three hexagrams");
                    int right=0;
                    int columnWidth=diagrams.getComponent(0).getWidth();
                    for(Component card : diagrams.getComponents()) {
                        check(card.getX()>=right,"Column order");
                        right=card.getX()+card.getWidth();
                        check(Math.abs(card.getWidth()-columnWidth)<=1 && right<=width,"Equal visible columns");
                        Component figure=((BorderLayout)((JPanel)card).getLayout()).getLayoutComponent(BorderLayout.CENTER);
                        check(figure.getHeight()>=70,"Six lines fit");
                        Rectangle bounds=SwingUtilities.convertRectangle(figure.getParent(),figure.getBounds(),diagrams);
                        int x=bounds.x+(bounds.width-70)/2+5;
                        int y=bounds.y+(bounds.height-70)/2+2;
                        for(int line=0;line<6;line++) {
                            int color=image.getRGB(x,y+line*13);
                            check(color==0xff38251e || color==0xff973c31,"Visible line "+line);
                        }
                    }
                }
            }
            Desktop.Cover cover=new Desktop.Cover();
            cover.setBackground(Color.decode("#B9A184"));
            BufferedImage image=render(cover,1024,700);
            check(image.getRGB(5,50)==0xffae9476,"Binding strip");
            check(image.getRGB(950,19)==0xff512a23,"Window lattice");
        });
    }

    private static void cityTest() throws Exception {
        try (DesktopCityLookup lookup = new DesktopCityLookup()) {
            City toronto = lookup.search("多伦多",10).get(0);
            check(toronto.getName().equals("Toronto"),"Chinese city search");
            check(toronto.getDisplayName(false).contains("多伦多"),"Chinese display");
            City guangzhou = lookup.search("Guangzhou",10).get(0);
            check(guangzhou.getDisplayName(false).contains("广州"),"Guangzhou");
            check(lookup.findById(toronto.getId()).getLongitude()==toronto.getLongitude(),"Saved city");
            check(lookup.search("London",10).size()>=2,"Disambiguation");
            check(lookup.search("",10).isEmpty(),"Blank query");
            check(lookup.search("' OR 1=1 --",10).isEmpty(),"Parameterized query");
        }
    }

    public static void main(String[] args) throws Exception {
        headingTest();
        textTest();
        compassTest();
        uiTest();
        if (args.length==0 || !args[0].equals("--without-jdbc")) cityTest();
        System.out.println("Desktop smoke tests passed");
    }
}
