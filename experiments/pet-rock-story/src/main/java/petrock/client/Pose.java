package petrock.client;

import com.geckolib.constant.dataticket.DataTicket;

final class Pose {
    static final DataTicket<float[]> PUPILS = DataTicket.create("petrock_pupils", float[].class);
    static final DataTicket<Float> HAT = DataTicket.create("petrock_hat", Float.class);
    static final DataTicket<Integer> LOOK = DataTicket.create("petrock_look", Integer.class);
    static final DataTicket<Boolean> WET = DataTicket.create("petrock_wet", Boolean.class);
}
