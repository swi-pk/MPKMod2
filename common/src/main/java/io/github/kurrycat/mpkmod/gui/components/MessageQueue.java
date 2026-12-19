package io.github.kurrycat.mpkmod.gui.components;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.FontRenderer;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Renderer2D;
import io.github.kurrycat.mpkmod.util.ColorUtil;
import io.github.kurrycat.mpkmod.util.MathUtil;
import io.github.kurrycat.mpkmod.util.Mouse;
import io.github.kurrycat.mpkmod.util.Vector2D;

import java.awt.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.stream.Collectors;

public class MessageQueue extends ResizableComponent {
    private final String name;
    @JsonProperty
    private final String messageReceiverID = "offset";
    @JsonProperty
    public Color backgroundColor = new Color(100, 100, 100, 40);
    @JsonProperty
    public Color messageBackgroundColor = new Color(31, 31, 31, 47);
    @JsonProperty
    public Color messageHighlightBackgroundColor = new Color(98, 255, 74, 157);
    @JsonProperty
    public Color messageColor = new Color(255, 255, 255, 255);
    @JsonProperty
    public Color edgeColor = new Color(100, 100, 100, 50);
    public Color selectedColor = new Color(255, 170, 0, 100);
    private ArrayList<Message> messages = new ArrayList<>();


    @JsonCreator
    public MessageQueue(@JsonProperty("displayName") String name) {
        this.name = name;
        this.setMinSize(new Vector2D(40, 22));
    }

    public static MessageQueue getReceiverFor(String receiverID, ArrayList<MessageQueue> queuesToSearch) {
        return queuesToSearch.stream().filter(messageQueue -> messageQueue.messageReceiverID.equals(receiverID)).findFirst().orElse(null);
    }

    /** Only the first queue with a name receives its messages. */
    @Override
    public boolean canBeCopied() {
        return false;
    }

    public void render(Vector2D mouse) {
        Renderer2D.drawRectWithEdge(getDisplayedPos(), getDisplayedSize(), 1, selected ? selectedColor : backgroundColor, edgeColor);
        //Renderer2D.drawRect(getDisplayedPos(), getDisplayedSize(), backgroundColor);
        if (highlighted) Renderer2D.drawDottedRect(getDisplayedPos(), getDisplayedSize(), 1, 1, 1, Color.BLACK);

        messages = messages.stream().filter(Message::isAlive).collect(Collectors.toCollection(ArrayList::new));

        double lineHeight = 10;
        for (int i = 0; i < messages.size() && (i + 1) * lineHeight <= getDisplayedSize().getY() - 2; i++) {
            messages.get(i).render(
                    new Vector2D(getDisplayedPos().getX() + 1, getDisplayedPos().getY() + getDisplayedSize().getY() - (i + 1) * lineHeight - 1),
                    new Vector2D(getDisplayedSize().getX() - 2, lineHeight)
            );
        }
        renderHoverEdges(mouse);
    }

    public void postMessage(String content, boolean highlighted) {
        postMessage(content, highlighted, null);
    }

    /** color: fills the message when highlighted, otherwise marks it with a square at its left edge. Null uses the queue's colors. */
    public void postMessage(String content, boolean highlighted, Color color) {
        Message message = new Message(this, content);
        message.color = color;
        if (highlighted) message.highlight();
        messages.add(0, message);
    }

    @JsonGetter("displayName")
    public String getName() {
        return this.name;
    }

    public static class Message {
        public String content;
        public Instant created;
        public MessageQueue parent;
        public boolean highlighted = false;
        public Color color = null;

        /**
         * max age in ms
         */
        public int maxAge = 10_000;
        /**
         * how many ms before maxAge it should start fading out
         */
        public int fadeOutTime = 1_000;

        public Message(MessageQueue parent, String content) {
            this.parent = parent;
            this.content = content;
            this.created = Instant.now();
        }

        public void render(Vector2D pos, Vector2D size) {
            long age = getAge();
            double fadeOutAlpha = age < maxAge - fadeOutTime ? 255 : MathUtil.map(maxAge - Math.min(age, maxAge), fadeOutTime, 0, 255, 0);

            Color backgroundColor = !highlighted ? parent.messageBackgroundColor :
                    color != null ? color : parent.messageHighlightBackgroundColor;

            Renderer2D.drawRect(pos, size,
                    ColorUtil.withAlpha(
                            backgroundColor,
                            Math.min(fadeOutAlpha, backgroundColor.getAlpha())
                    )
            );
            if (!highlighted && color != null) {
                // Square in the message's color at its left edge
                double square = 5;
                Renderer2D.drawRect(
                        new Vector2D(pos.getX() + (size.getY() - square) / 2, pos.getY() + (size.getY() - square) / 2),
                        new Vector2D(square, square),
                        ColorUtil.withAlpha(color, fadeOutAlpha)
                );
            }
            FontRenderer.drawCenteredString(this.content, pos.add(size.div(2)).add(0, 1),
                    ColorUtil.withAlpha(parent.messageColor, fadeOutAlpha), false);
        }

        public boolean isAlive() {
            return getAge() <= maxAge;
        }

        public long getAge() {
            return ChronoUnit.MILLIS.between(created, Instant.now());
        }

        public void highlight() {
            this.highlighted = true;
        }
    }
}
