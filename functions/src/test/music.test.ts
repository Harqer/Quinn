import { generateFullTrack } from "../api/music";
import { PubSub } from "@google-cloud/pubsub";
import * as admin from "firebase-admin";

// Mock external dependencies
jest.mock("@google-cloud/pubsub");
jest.mock("firebase-admin", () => ({
  database: jest.fn(() => ({
    ref: jest.fn().mockReturnThis(),
    set: jest.fn().mockResolvedValue(undefined),
  })),
}));

// Mock defineSecret to prevent runtime errors
jest.mock("firebase-functions/params", () => ({
  defineSecret: jest.fn(() => ({
    value: () => "fake_api_key",
  })),
}));

describe("generateFullTrack API (Pub/Sub + RTDB setup)", () => {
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

  it("should queue the track generation task to Pub/Sub and update RTDB status", async () => {
    // We are simulating an onCall function execution.
    // The `generateFullTrack` is wrapped in firebase-functions v2 `onCall`.
    // For testing, we extract the actual handler logic.
    const handler = (generateFullTrack as any).run;

    const request = {
      data: { prompt: "A chill lofi beat" },
      auth: { uid: "user123" }
    };

    const response = await handler(request);

    // Assert that we get a task ID back and status is PENDING
    expect(response.success).toBe(true);
    expect(response.status).toBe("PENDING");
    expect(typeof response.taskId).toBe("string");

    // Assert that Pub/Sub was called
    expect(mockPublishMessage).toHaveBeenCalledTimes(1);
    const pubsubDataArgs = mockPublishMessage.mock.calls[0][0].data;
    const payload = JSON.parse(Buffer.from(pubsubDataArgs).toString());
    
    expect(payload).toMatchObject({
      uid: "user123",
      prompt: "A chill lofi beat",
      taskId: response.taskId
    });

    // Assert that RTDB was updated
    const mockRef = admin.database().ref;
    const mockSet = admin.database().ref().set;
    expect(mockRef).toHaveBeenCalledWith(`tasks/${response.taskId}`);
    expect(mockSet).toHaveBeenCalledWith(expect.objectContaining({
      status: "PENDING",
      type: "music_generation",
      prompt: "A chill lofi beat"
    }));
  });
});
