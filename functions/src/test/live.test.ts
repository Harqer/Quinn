import { publishTelemetry } from "../api/live";
import { PubSub } from "@google-cloud/pubsub";

// Mock external dependencies
jest.mock("@google-cloud/pubsub");

// Mock defineSecret to prevent runtime errors
jest.mock("firebase-functions/params", () => ({
  defineSecret: jest.fn(() => ({
    value: () => "fake_api_key",
  })),
}));

describe("publishTelemetry API (Pub/Sub setup)", () => {
  let mockPublishMessage: jest.Mock;

  beforeEach(() => {
    mockPublishMessage = jest.fn().mockResolvedValue("message-id");
    (PubSub as unknown as jest.Mock).mockImplementation(() => ({
      topic: jest.fn().mockReturnValue({
        publishMessage: mockPublishMessage,
      }),
    }));
    jest.clearAllMocks();
  });

  it("should queue live telemetry to Pub/Sub", async () => {
    const handler = (publishTelemetry as any).run;

    const request = {
      data: { 
        sessionId: "session123",
        event: "coordinates_update",
        payload: { x: 10, y: 20 }
      },
      auth: { uid: "user123" }
    };

    const response = await handler(request);

    // Assert success
    expect(response.success).toBe(true);

    // Assert that Pub/Sub was called
    expect(mockPublishMessage).toHaveBeenCalledTimes(1);
    const pubsubDataArgs = mockPublishMessage.mock.calls[0][0].data;
    const payload = JSON.parse(Buffer.from(pubsubDataArgs).toString());
    
    expect(payload).toMatchObject({
      uid: "user123",
      sessionId: "session123",
      event: "coordinates_update",
      payload: { x: 10, y: 20 }
    });
  });
});
